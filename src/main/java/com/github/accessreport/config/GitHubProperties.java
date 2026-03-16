package com.github.accessreport.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "github.api")
public class GitHubProperties {

    @NotBlank(message = "GitHub API base URL must be configured")
    private String baseUrl = "https://api.github.com";

    @NotBlank(message = "GitHub API token must be provided via GITHUB_TOKEN environment variable")
    private String token;

    @Min(1)
    private int connectTimeoutSeconds = 10;

    @Min(1)
    private int readTimeoutSeconds = 30;

    @Min(1)
    private int maxConcurrentRequests = 20;

    @Min(1)
    private int retryAttempts = 3;

    @Min(100)
    private long retryBackoffMillis = 500;
}
