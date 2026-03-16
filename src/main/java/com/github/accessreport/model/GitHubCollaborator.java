package com.github.accessreport.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GitHubCollaborator {

    private Long id;
    private String login;
    private String type;

    @JsonProperty("site_admin")
    private boolean siteAdmin;

    @JsonProperty("html_url")
    private String htmlUrl;

    // Nested permissions object from GitHub API
    private Permissions permissions;

    @JsonProperty("role_name")
    private String roleName;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Permissions {
        private boolean pull;
        private boolean triage;
        private boolean push;
        private boolean maintain;
        private boolean admin;

        /**
         * Returns the highest permission level as a human-readable string.
         */
        public String highestRole() {
            if (admin) return "admin";
            if (maintain) return "maintain";
            if (push) return "write";
            if (triage) return "triage";
            return "read";
        }
    }
}
