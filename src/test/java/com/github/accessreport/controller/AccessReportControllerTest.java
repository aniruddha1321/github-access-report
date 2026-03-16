package com.github.accessreport.controller;

import com.github.accessreport.model.AccessReportResponse;
import com.github.accessreport.service.AccessReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccessReportController.class)
class AccessReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AccessReportService accessReportService;

    @Test
    @DisplayName("GET /api/v1/orgs/{org}/access-report returns 200 with structured JSON")
    void getAccessReport_returns200() throws Exception {
        AccessReportResponse.UserRepositoryAccess access =
            AccessReportResponse.UserRepositoryAccess.builder()
                .repositoryName("my-repo")
                .repositoryFullName("my-org/my-repo")
                .visibility("private")
                .permission("write")
                .accessSource("direct")
                .archived(false)
                .build();

        AccessReportResponse report = AccessReportResponse.builder()
            .organization("my-org")
            .generatedAt(Instant.now())
            .summary(AccessReportResponse.ReportSummary.builder()
                .totalRepositories(1)
                .totalUsers(1)
                .totalAccessEntries(1)
                .generationTimeMs(120)
                .build())
            .userAccessMap(Map.of("alice", List.of(access)))
            .build();

        when(accessReportService.buildReport("my-org")).thenReturn(report);

        mockMvc.perform(get("/api/v1/orgs/my-org/access-report")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.organization", is("my-org")))
            .andExpect(jsonPath("$.summary.totalRepositories", is(1)))
            .andExpect(jsonPath("$.summary.totalUsers", is(1)))
            .andExpect(jsonPath("$.userAccessMap.alice", hasSize(1)))
            .andExpect(jsonPath("$.userAccessMap.alice[0].repositoryName", is("my-repo")))
            .andExpect(jsonPath("$.userAccessMap.alice[0].permission", is("write")));
    }

    @Test
    @DisplayName("GET /api/v1/orgs/{org}/access-report - unknown org returns 404")
    void getAccessReport_orgNotFound_returns404() throws Exception {
        when(accessReportService.buildReport("ghost-org"))
            .thenThrow(new com.github.accessreport.exception.OrganizationNotFoundException("ghost-org"));

        mockMvc.perform(get("/api/v1/orgs/ghost-org/access-report")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status", is(404)));
    }
}
