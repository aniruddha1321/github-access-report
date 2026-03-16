package com.github.accessreport.service;

import com.github.accessreport.client.GitHubApiClient;
import com.github.accessreport.config.CacheConfig;
import com.github.accessreport.config.GitHubProperties;
import com.github.accessreport.model.AccessReportResponse;
import com.github.accessreport.model.AccessReportResponse.ReportSummary;
import com.github.accessreport.model.AccessReportResponse.UserRepositoryAccess;
import com.github.accessreport.model.GitHubCollaborator;
import com.github.accessreport.model.GitHubRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core service that aggregates GitHub data into a user → repository access report.
 *
 * <h3>Strategy</h3>
 * <ol>
 *   <li>Fetch all repositories for the org in parallel batches.</li>
 *   <li>For each repository, fetch all collaborators (affiliation=all) concurrently,
 *       bounded by {@code maxConcurrentRequests} to avoid rate-limiting.</li>
 *   <li>Invert the repo → users map into user → repos for the response.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccessReportService {

    private final GitHubApiClient gitHubApiClient;
    private final GitHubProperties properties;

    /**
     * Builds the full access report for an organization.
     * Results are cached for 10 minutes (see {@link CacheConfig}).
     *
     * @param org GitHub organization name
     * @return populated AccessReportResponse
     */
    @Cacheable(value = CacheConfig.REPORT_CACHE, key = "#org")
    public AccessReportResponse buildReport(String org) {
        log.info("Building access report for organization: {}", org);
        long startMs = System.currentTimeMillis();

        // Step 1: Fetch all repositories
        List<GitHubRepository> repositories = gitHubApiClient
            .getOrganizationRepositories(org)
            .collectList()
            .block();

        if (repositories == null || repositories.isEmpty()) {
            log.warn("No repositories found for organization: {}", org);
            return emptyReport(org, startMs);
        }
        log.info("Found {} repositories in org: {}", repositories.size(), org);

        // Step 2: Fetch collaborators for all repos in parallel (bounded concurrency)
        // Map: repoName -> list of collaborators
        Map<GitHubRepository, List<GitHubCollaborator>> repoCollaborators =
            fetchCollaboratorsParallel(org, repositories);

        // Step 3: Invert to user -> list of repository accesses
        Map<String, List<UserRepositoryAccess>> userAccessMap =
            buildUserAccessMap(repoCollaborators);

        // Step 4: Sort each user's repo list alphabetically for readability
        userAccessMap.values().forEach(list ->
            list.sort(Comparator.comparing(UserRepositoryAccess::getRepositoryName)));

        long elapsed = System.currentTimeMillis() - startMs;
        int totalEntries = userAccessMap.values().stream().mapToInt(List::size).sum();

        log.info("Report generated for {} in {}ms: {} repos, {} users, {} access entries",
            org, elapsed, repositories.size(), userAccessMap.size(), totalEntries);

        return AccessReportResponse.builder()
            .organization(org)
            .generatedAt(Instant.now())
            .summary(ReportSummary.builder()
                .totalRepositories(repositories.size())
                .totalUsers(userAccessMap.size())
                .totalAccessEntries(totalEntries)
                .generationTimeMs(elapsed)
                .build())
            .userAccessMap(userAccessMap)
            .build();
    }

    /**
     * Fetches collaborators for every repository concurrently.
     * Concurrency is bounded by {@code github.api.max-concurrent-requests}.
     */
    private Map<GitHubRepository, List<GitHubCollaborator>> fetchCollaboratorsParallel(
        String org, List<GitHubRepository> repositories) {

        Map<GitHubRepository, List<GitHubCollaborator>> result = new ConcurrentHashMap<>();

        Flux.fromIterable(repositories)
            .flatMap(repo ->
                gitHubApiClient
                    .getRepositoryCollaborators(org, repo.getName(), "all")
                    .collectList()
                    .map(collaborators -> {
                        result.put(repo, collaborators);
                        return repo;
                    })
                    .onErrorResume(ex -> {
                        log.warn("Failed to fetch collaborators for repo {}/{}: {}",
                            org, repo.getName(), ex.getMessage());
                        result.put(repo, Collections.emptyList());
                        return Mono.just(repo);
                    }),
                properties.getMaxConcurrentRequests()   // bounded parallelism
            )
            .subscribeOn(Schedulers.boundedElastic())
            .blockLast();

        return result;
    }

    /**
     * Inverts a (repo → collaborators) map into (username → list of UserRepositoryAccess).
     */
    private Map<String, List<UserRepositoryAccess>> buildUserAccessMap(
        Map<GitHubRepository, List<GitHubCollaborator>> repoCollaborators) {

        Map<String, List<UserRepositoryAccess>> userMap = new HashMap<>();

        for (Map.Entry<GitHubRepository, List<GitHubCollaborator>> entry : repoCollaborators.entrySet()) {
            GitHubRepository repo = entry.getKey();
            List<GitHubCollaborator> collaborators = entry.getValue();

            for (GitHubCollaborator collaborator : collaborators) {
                String username = collaborator.getLogin();
                String permission = resolvePermission(collaborator);

                UserRepositoryAccess access = UserRepositoryAccess.builder()
                    .repositoryName(repo.getName())
                    .repositoryFullName(repo.getFullName())
                    .visibility(repo.getVisibility() != null ? repo.getVisibility()
                        : (repo.isPrivate() ? "private" : "public"))
                    .permission(permission)
                    .accessSource("direct")     // GitHub API /collaborators already merges team+direct
                    .archived(repo.isArchived())
                    .build();

                userMap.computeIfAbsent(username, k -> new ArrayList<>()).add(access);
            }
        }

        return userMap;
    }

    /**
     * Resolves the effective permission for a collaborator, preferring the
     * explicit role_name when present, falling back to the permissions object.
     */
    private String resolvePermission(GitHubCollaborator collaborator) {
        if (collaborator.getRoleName() != null && !collaborator.getRoleName().isBlank()) {
            return collaborator.getRoleName();
        }
        if (collaborator.getPermissions() != null) {
            return collaborator.getPermissions().highestRole();
        }
        return "read";
    }

    private AccessReportResponse emptyReport(String org, long startMs) {
        return AccessReportResponse.builder()
            .organization(org)
            .generatedAt(Instant.now())
            .summary(ReportSummary.builder()
                .totalRepositories(0)
                .totalUsers(0)
                .totalAccessEntries(0)
                .generationTimeMs(System.currentTimeMillis() - startMs)
                .build())
            .userAccessMap(Collections.emptyMap())
            .build();
    }
}
