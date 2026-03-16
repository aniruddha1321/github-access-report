package com.github.accessreport.controller;

import com.github.accessreport.model.AccessReportResponse;
import com.github.accessreport.service.AccessReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
@Tag(name = "Access Report", description = "GitHub organization repository access report endpoints")
public class AccessReportController {

    private final AccessReportService accessReportService;

    /**
     * GET /api/v1/orgs/{org}/access-report
     *
     * Returns a JSON report mapping each user to the repositories they can access
     * within the specified GitHub organization.
     */
    @GetMapping(value = "/orgs/{org}/access-report", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
        summary = "Get organization access report",
        description = "Returns an aggregated report showing which users have access to which repositories " +
            "within the given GitHub organization, along with their permission levels."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Report generated successfully",
            content = @Content(schema = @Schema(implementation = AccessReportResponse.class))),
        @ApiResponse(responseCode = "401", description = "GitHub authentication failed"),
        @ApiResponse(responseCode = "403", description = "Insufficient permissions or rate limit exceeded"),
        @ApiResponse(responseCode = "404", description = "Organization not found"),
        @ApiResponse(responseCode = "503", description = "GitHub API unavailable after retries")
    })
    public ResponseEntity<AccessReportResponse> getAccessReport(
        @Parameter(description = "GitHub organization name", example = "my-org", required = true)
        @PathVariable String org
    ) {
        log.info("Access report requested for org: {}", org);
        AccessReportResponse report = accessReportService.buildReport(org);
        return ResponseEntity.ok(report);
    }
}
