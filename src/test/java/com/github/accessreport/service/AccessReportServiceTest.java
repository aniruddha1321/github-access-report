package com.github.accessreport.service;

import com.github.accessreport.client.GitHubApiClient;
import com.github.accessreport.config.GitHubProperties;
import com.github.accessreport.model.AccessReportResponse;
import com.github.accessreport.model.GitHubCollaborator;
import com.github.accessreport.model.GitHubRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessReportServiceTest {

    @Mock
    private GitHubApiClient gitHubApiClient;

    @Mock
    private GitHubProperties properties;

    @InjectMocks
    private AccessReportService accessReportService;

    @BeforeEach
    void setUp() {
        when(properties.getMaxConcurrentRequests()).thenReturn(5);
    }

    @Test
    @DisplayName("buildReport - returns correct user-to-repo mapping")
    void buildReport_correctMapping() {
        // Arrange
        String org = "test-org";

        GitHubRepository repo1 = new GitHubRepository();
        repo1.setId(1L);
        repo1.setName("repo-one");
        repo1.setFullName("test-org/repo-one");
        repo1.setVisibility("private");
        repo1.setPrivate(true);

        GitHubRepository repo2 = new GitHubRepository();
        repo2.setId(2L);
        repo2.setName("repo-two");
        repo2.setFullName("test-org/repo-two");
        repo2.setVisibility("public");

        GitHubCollaborator adminUser = buildCollaborator(1L, "alice", true, true, true, true, true);
        GitHubCollaborator readUser  = buildCollaborator(2L, "bob",   true, false, false, false, false);
        GitHubCollaborator writeUser = buildCollaborator(3L, "carol", true, false, true, false, false);

        when(gitHubApiClient.getOrganizationRepositories(org))
            .thenReturn(Flux.just(repo1, repo2));

        when(gitHubApiClient.getRepositoryCollaborators(eq(org), eq("repo-one"), anyString()))
            .thenReturn(Flux.just(adminUser, readUser));

        when(gitHubApiClient.getRepositoryCollaborators(eq(org), eq("repo-two"), anyString()))
            .thenReturn(Flux.just(writeUser, readUser));

        // Act
        AccessReportResponse report = accessReportService.buildReport(org);

        // Assert
        assertThat(report.getOrganization()).isEqualTo(org);
        assertThat(report.getSummary().getTotalRepositories()).isEqualTo(2);
        assertThat(report.getSummary().getTotalUsers()).isEqualTo(3);

        // alice only has repo-one
        assertThat(report.getUserAccessMap()).containsKey("alice");
        assertThat(report.getUserAccessMap().get("alice"))
            .hasSize(1)
            .allMatch(a -> a.getRepositoryName().equals("repo-one"));

        // carol only has repo-two
        assertThat(report.getUserAccessMap()).containsKey("carol");
        assertThat(report.getUserAccessMap().get("carol"))
            .hasSize(1)
            .allMatch(a -> a.getRepositoryName().equals("repo-two"));

        // bob has both repos
        assertThat(report.getUserAccessMap()).containsKey("bob");
        assertThat(report.getUserAccessMap().get("bob")).hasSize(2);
    }

    @Test
    @DisplayName("buildReport - returns empty report when org has no repositories")
    void buildReport_noRepositories_returnsEmpty() {
        when(gitHubApiClient.getOrganizationRepositories("empty-org"))
            .thenReturn(Flux.empty());

        AccessReportResponse report = accessReportService.buildReport("empty-org");

        assertThat(report.getSummary().getTotalRepositories()).isZero();
        assertThat(report.getSummary().getTotalUsers()).isZero();
        assertThat(report.getUserAccessMap()).isEmpty();
    }

    @Test
    @DisplayName("buildReport - repos with no collaborators do not appear in user map")
    void buildReport_repoWithNoCollaborators_notInUserMap() {
        GitHubRepository repo = new GitHubRepository();
        repo.setId(1L);
        repo.setName("orphan-repo");
        repo.setFullName("test-org/orphan-repo");

        when(gitHubApiClient.getOrganizationRepositories("test-org"))
            .thenReturn(Flux.just(repo));
        when(gitHubApiClient.getRepositoryCollaborators(eq("test-org"), eq("orphan-repo"), anyString()))
            .thenReturn(Flux.empty());

        AccessReportResponse report = accessReportService.buildReport("test-org");

        assertThat(report.getSummary().getTotalUsers()).isZero();
        assertThat(report.getUserAccessMap()).isEmpty();
    }

    @Test
    @DisplayName("buildReport - permission is resolved from permissions object")
    void buildReport_permissionResolution() {
        GitHubRepository repo = new GitHubRepository();
        repo.setId(1L);
        repo.setName("perm-repo");
        repo.setFullName("test-org/perm-repo");
        repo.setVisibility("private");

        GitHubCollaborator maintainer = buildCollaborator(10L, "dave", true, false, true, true, false);

        when(gitHubApiClient.getOrganizationRepositories("test-org"))
            .thenReturn(Flux.just(repo));
        when(gitHubApiClient.getRepositoryCollaborators(anyString(), anyString(), anyString()))
            .thenReturn(Flux.just(maintainer));

        AccessReportResponse report = accessReportService.buildReport("test-org");

        List<AccessReportResponse.UserRepositoryAccess> accesses = report.getUserAccessMap().get("dave");
        assertThat(accesses).hasSize(1);
        assertThat(accesses.get(0).getPermission()).isEqualTo("maintain");
    }

    // -----------------------------------------------------------------------
    // helpers
    // -----------------------------------------------------------------------

    private GitHubCollaborator buildCollaborator(
            long id, String login,
            boolean pull, boolean triage, boolean push, boolean maintain, boolean admin) {
        GitHubCollaborator c = new GitHubCollaborator();
        c.setId(id);
        c.setLogin(login);
        c.setType("User");

        GitHubCollaborator.Permissions perms = new GitHubCollaborator.Permissions();
        perms.setPull(pull);
        perms.setTriage(triage);
        perms.setPush(push);
        perms.setMaintain(maintain);
        perms.setAdmin(admin);
        c.setPermissions(perms);
        return c;
    }
}
