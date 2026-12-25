package com.powerassetintelligence.infrastructure.web;

import com.powerassetintelligence.application.dto.MaintenanceResponse;
import com.powerassetintelligence.application.port.in.RecordMaintenanceUseCase;
import com.powerassetintelligence.application.port.in.GetMaintenanceByAssetUseCase;
import com.powerassetintelligence.application.port.out.PageResult;
import com.powerassetintelligence.infrastructure.web.dto.MaintenanceCreateRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assets/{assetId}/maintenance-records")
public class MaintenanceController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "repairDate",
            "maintenanceType",
            "description",
            "repairCost",
            "failureCode",
            "performedBy",
            "createdAt"
    );

    private final RecordMaintenanceUseCase recordMaintenanceUseCase;
    private final GetMaintenanceByAssetUseCase getMaintenanceByAssetUseCase;

    public MaintenanceController(
            RecordMaintenanceUseCase recordMaintenanceUseCase,
            GetMaintenanceByAssetUseCase getMaintenanceByAssetUseCase
    ) {
        this.recordMaintenanceUseCase = recordMaintenanceUseCase;
        this.getMaintenanceByAssetUseCase = getMaintenanceByAssetUseCase;
    }

    @PostMapping
    public ResponseEntity<MaintenanceResponse> create(
            @PathVariable UUID assetId,
            @Valid @RequestBody MaintenanceCreateRequest request
    ) {
        MaintenanceResponse response = recordMaintenanceUseCase.execute(assetId, MaintenanceWebMapper.toCreateCommand(request));
        return ResponseEntity.created(URI.create("/api/v1/assets/" + assetId + "/maintenance-records/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResult<MaintenanceResponse> findByAsset(
            @PathVariable UUID assetId,
            @PageableDefault(size = 50, sort = "repairDate") Pageable pageable
    ) {
        var pageRequest = WebPageMapper.toPageRequest(pageable, ALLOWED_SORT_FIELDS);
        var result = getMaintenanceByAssetUseCase.findByAsset(assetId, pageRequest);
        return new PageResult<>(result.content().stream().toList(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }
}
