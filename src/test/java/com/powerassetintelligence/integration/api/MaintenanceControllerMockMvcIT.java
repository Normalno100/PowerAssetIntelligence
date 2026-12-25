package com.powerassetintelligence.integration.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.powerassetintelligence.domain.model.AssetCriticality;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;
import com.powerassetintelligence.domain.model.MaintenanceType;
import com.powerassetintelligence.infrastructure.persistence.entity.AssetEntity;
import com.powerassetintelligence.infrastructure.persistence.repository.AssetRepository;
import com.powerassetintelligence.infrastructure.web.dto.MaintenanceCreateRequest;
import com.powerassetintelligence.testsupport.BaseIntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@AutoConfigureMockMvc
class MaintenanceControllerMockMvcIT extends BaseIntegrationTest {

    private static final UUID ASSET_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AssetRepository assetRepository;

    @Test
    void createShouldReturn400WhenRepairDateInFuture() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().plusDays(1),
                MaintenanceType.REPAIR,
                "Replaced bushing",
                BigDecimal.valueOf(15000.00),
                "FAULT-001",
                "John Doe",
                List.of("bushing-1", "gasket-set")
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createShouldReturn400WhenRepairCostIsNegative() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.REPAIR,
                "Replaced bushing",
                BigDecimal.valueOf(-1),
                null,
                "John Doe",
                List.of()
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createShouldReturn400WhenDescriptionIsBlank() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.REPAIR,
                "   ",
                BigDecimal.valueOf(1000),
                null,
                "John Doe",
                List.of()
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createShouldReturn400WhenPerformedByIsBlank() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.REPAIR,
                "Replaced bushing",
                BigDecimal.valueOf(1000),
                null,
                "   ",
                List.of()
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createShouldReturn400WhenDescriptionExceedsMaxLength() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.REPAIR,
                "a".repeat(2001),
                BigDecimal.valueOf(1000),
                null,
                "John Doe",
                List.of()
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createShouldReturn400WhenReplacedComponentIsBlank() throws Exception {
        MaintenanceCreateRequest request = new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.COMPONENT_REPLACEMENT,
                "Replaced component",
                BigDecimal.valueOf(1000),
                null,
                "John Doe",
                List.of("bushing-1", "   ")
        );

        postRequest(ASSET_ID, request).andExpect(status().isBadRequest());
    }

    @Test
    void createHistoricalMaintenanceShouldNotChangeAssetStatus() throws Exception {
        UUID assetId = UUID.randomUUID();
        saveActiveAsset(assetId, "TX-HIST-001");

        postRequest(assetId, validRequest())
                .andExpect(status().isCreated());

        assertEquals(AssetStatus.ACTIVE, assetRepository.findById(assetId).orElseThrow().getStatus());
    }

    @Test
    void createTodayMaintenanceShouldTransitionAssetToUnderMaintenance() throws Exception {
        UUID assetId = UUID.randomUUID();
        saveActiveAsset(assetId, "TX-TODAY-001");

        postRequest(assetId, new MaintenanceCreateRequest(
                LocalDate.now(),
                MaintenanceType.REPAIR,
                "Replaced bushing",
                BigDecimal.valueOf(15000.00),
                "FAULT-001",
                "John Doe",
                List.of("bushing-1")
        )).andExpect(status().isCreated());

        assertEquals(
                AssetStatus.UNDER_MAINTENANCE,
                assetRepository.findById(assetId).orElseThrow().getStatus()
        );
    }

    private void saveActiveAsset(UUID assetId, String name) {
        assetRepository.saveAndFlush(new AssetEntity(
                assetId,
                AssetType.TRANSFORMER,
                name,
                LocalDate.of(2020, 1, 1),
                AssetStatus.ACTIVE,
                "Substation A",
                "Siemens",
                AssetCriticality.HIGH,
                25,
                Collections.emptyMap()
        ));
    }

    private MaintenanceCreateRequest validRequest() {
        return new MaintenanceCreateRequest(
                LocalDate.now().minusDays(1),
                MaintenanceType.REPAIR,
                "Replaced bushing",
                BigDecimal.valueOf(15000.00),
                "FAULT-001",
                "John Doe",
                List.of("bushing-1", "gasket-set")
        );
    }

    private ResultActions postRequest(UUID assetId, MaintenanceCreateRequest request) throws Exception {
        return mockMvc.perform(post("/api/v1/assets/{assetId}/maintenance-records", assetId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }
}
