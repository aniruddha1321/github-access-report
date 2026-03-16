package com.github.accessreport.client;

import com.github.accessreport.config.GitHubProperties;
import com.github.accessreport.exception.GitHubApiException;
import com.github.accessreport.exception.GitHubRateLimitException;
import com.github.accessreport.exception.OrganizationNotFoundException;
import com.github.accessreport.model.GitHubCollaborator;
import com.github.accessreport.model.GitHubRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

@Slf4j
@Component
@RequiredArgsConstructor
public class GitHubApiClient {

    private static final int PAGE_SIZE = 100;

    private final WebClient gitHubWebClient;
    private final GitHubProperties properties;

    public Flux<GitHubRepository> getOrganizationRepositories(String org) {
        log.info("Fetching repositories for organization: {}", org);
        return fetchAllPages(
                page -> gitHubWebClient.get()
                        .uri("/orgs/{org}/repos?type=all&per_page={size}&page={page}", org, PAGE_SIZE, page)
                        .retrieve()
                        .onStatus(HttpStatus.NOT_FOUND::equals, response ->
                                Mono.error(new OrganizationNotFoundException(org)))
                        .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                                response -> response.bodyToMono(String.class)
                                        .flatMap(body -> Mono.error(new GitHubApiException(
                                                "GitHub API error " + response.statusCode().value() + ": " + body,
                                                response.statusCode().value()))))
                        .bodyToMono(new ParameterizedTypeReference<List<GitHubRepository>>() {})
                        .doOnNext(list -> log.info("Fetched page with {} repos", list == null ? 0 : list.size()))
                        .doOnError(err -> log.error("Error fetching repos: {} - {}", err.getClass().getName(), err.getMessage()))
                        .defaultIfEmpty(Collections.emptyList())
        );
    }

    public Flux<GitHubCollaborator> getRepositoryCollaborators(String org, String repo, String affiliation) {
        log.debug("Fetching collaborators for {}/{} (affiliation={})", org, repo, affiliation);
        return fetchAllPages(
                page -> gitHubWebClient.get()
                        .uri("/repos/{org}/{repo}/collaborators?affiliation={aff}&per_page={size}&page={page}",
                                org, repo, affiliation, PAGE_SIZE, page)
                        .retrieve()
                        .onStatus(HttpStatus.NOT_FOUND::equals, response ->
                                Mono.error(new GitHubApiException("Repository not found: " + org + "/" + repo, 404)))
                        .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                                response -> response.bodyToMono(String.class)
                                        .flatMap(body -> Mono.error(new GitHubApiException(
                                                "GitHub API error " + response.statusCode().value() + ": " + body,
                                                response.statusCode().value()))))
                        .bodyToMono(new ParameterizedTypeReference<List<GitHubCollaborator>>() {})
                        .defaultIfEmpty(Collections.emptyList())
        );
    }

    private <T> Flux<T> fetchAllPages(Function<Integer, Mono<List<T>>> fetcher) {
        return Flux.range(1, Integer.MAX_VALUE)
                .concatMap(page ->
                        fetcher.apply(page)
                                .retryWhen(buildRetrySpec())
                )
                .takeWhile(items -> items != null && !items.isEmpty())
                .flatMap(Flux::fromIterable);
    }

    private Retry buildRetrySpec() {
        return Retry.backoff(properties.getRetryAttempts(), Duration.ofMillis(properties.getRetryBackoffMillis()))
                .filter(this::isRetryable)
                .onRetryExhaustedThrow((spec, signal) ->
                        new GitHubApiException(
                                "GitHub API request failed after retries: " + signal.failure().getMessage(), 503));
    }

    private boolean isRetryable(Throwable throwable) {
        if (throwable instanceof GitHubRateLimitException) return false;
        if (throwable instanceof WebClientResponseException ex) {
            int code = ex.getStatusCode().value();
            return code == 500 || code == 502 || code == 503 || code == 504;
        }
        return true;
    }
}