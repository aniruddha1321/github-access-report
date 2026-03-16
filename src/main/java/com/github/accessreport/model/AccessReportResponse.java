package com.github.accessreport.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Top-level response object for the access report API.
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccessReportResponse {

    private String organization;
    private Instant generatedAt;
    private ReportSummary summary;

    /** Map of username -> list of repositories they can access */
    private Map<String, List<UserRepositoryAccess>> userAccessMap;

    @Data
    @Builder
    public static class ReportSummary {
        private int totalRepositories;
        private int totalUsers;
        private int totalAccessEntries;
        private long generationTimeMs;
    }

    @Data
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class UserRepositoryAccess {
        private String repositoryName;
        private String repositoryFullName;
        private String visibility;        // public / private / internal
        private String permission;        // admin / maintain / write / triage / read
        private String accessSource;      // direct / team
        private String teamName;          // populated when accessSource is "team"
        private boolean archived;
    }
}
