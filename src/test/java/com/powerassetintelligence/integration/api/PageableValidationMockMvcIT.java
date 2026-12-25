package com.powerassetintelligence.integration.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.powerassetintelligence.testsupport.BaseIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class PageableValidationMockMvcIT extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void assetSearchShouldRejectHugePageSize() throws Exception {
        mockMvc.perform(get("/api/v1/assets").param("size", "100000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid query parameter"));
    }

    @Test
    void assetSearchShouldRejectSizeAboveLimit() throws Exception {
        mockMvc.perform(get("/api/v1/assets").param("size", "201"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assetSearchShouldAcceptMaxPageSizeAndAllowedSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets")
                        .param("size", "200")
                        .param("sort", "name,desc"))
                .andExpect(status().isOk());
    }

    @Test
    void assetSearchShouldUseDefaultSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void assetSearchShouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets").param("sort", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid query parameter"));
    }

    @Test
    void assetSearchShouldRejectNestedSortPath() throws Exception {
        mockMvc.perform(get("/api/v1/assets").param("sort", "technicalParameters.kv"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void telemetryHistoryShouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets/{assetId}/telemetry", UUID.randomUUID())
                        .param("sort", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void maintenanceHistoryShouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets/{assetId}/maintenance-records", UUID.randomUUID())
                        .param("sort", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void riskHistoryShouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/v1/assets/{assetId}/risk-assessments", UUID.randomUUID())
                        .param("sort", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void topRiskyShouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/v1/risk-assessments/top-risky")
                        .param("sort", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assetSearchShouldFallBackToDefaultForZeroPageSize() throws Exception {
        mockMvc.perform(get("/api/v1/assets")
                        .param("size", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(20));
    }
}
