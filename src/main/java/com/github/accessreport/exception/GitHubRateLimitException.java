package com.github.accessreport.exception;

/**
 * Thrown when the GitHub API rate limit is exceeded (HTTP 429 / 403 with rate-limit header).
 */
public class GitHubRateLimitException extends GitHubApiException {

    private final long resetEpochSeconds;

    public GitHubRateLimitException(String message, long resetEpochSeconds) {
        super(message, 429);
        this.resetEpochSeconds = resetEpochSeconds;
    }

    public long getResetEpochSeconds() {
        return resetEpochSeconds;
    }
}
