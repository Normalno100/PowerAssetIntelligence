package com.powerassetintelligence.infrastructure.web;

import com.powerassetintelligence.application.dto.AssetResponse;
import com.powerassetintelligence.application.port.in.RegisterAssetUseCase;
import com.powerassetintelligence.application.port.in.SearchAssetsUseCase;
import com.powerassetintelligence.application.port.in.GetAssetByIdUseCase;
import com.powerassetintelligence.application.port.in.UpdateAssetUseCase;
import com.powerassetintelligence.application.port.in.DecommissionAssetUseCase;
import com.powerassetintelligence.application.port.out.PageResult;
import com.powerassetintelligence.domain.model.AssetCriticality;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;
import com.powerassetintelligence.infrastructure.web.dto.AssetCreateRequest;
import com.powerassetintelligence.infrastructure.web.dto.AssetUpdateRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assets")
public class AssetController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "type",
            "name",
            "installationDate",
            "status",
            "location",
            "manufacturer",
            "criticality",
            "expectedServiceLifeYears",
            "version",
            "createdAt",
            "updatedAt"
    );

    private final RegisterAssetUseCase registerAssetUseCase;
    private final SearchAssetsUseCase searchAssetsUseCase;
    private final GetAssetByIdUseCase getAssetByIdUseCase;
    private final UpdateAssetUseCase updateAssetUseCase;
    private final DecommissionAssetUseCase decommissionAssetUseCase;

    public AssetController(
            RegisterAssetUseCase registerAssetUseCase,
            SearchAssetsUseCase searchAssetsUseCase,
            GetAssetByIdUseCase getAssetByIdUseCase,
            UpdateAssetUseCase updateAssetUseCase,
            DecommissionAssetUseCase decommissionAssetUseCase
    ) {
        this.registerAssetUseCase = registerAssetUseCase;
        this.searchAssetsUseCase = searchAssetsUseCase;
        this.getAssetByIdUseCase = getAssetByIdUseCase;
        this.updateAssetUseCase = updateAssetUseCase;
        this.decommissionAssetUseCase = decommissionAssetUseCase;
    }

    @PostMapping
    public ResponseEntity<AssetResponse> create(@Valid @RequestBody AssetCreateRequest request) {
        AssetResponse response = registerAssetUseCase.execute(AssetWebMapper.toCreateCommand(request));
        return ResponseEntity.created(URI.create("/api/v1/assets/" + response.id())).body(response);
    }

    @GetMapping
    public PageResult<AssetResponse> search(
            @RequestParam(required = false) AssetType type,
            @RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) AssetCriticality criticality,
            @RequestParam(required = false) String location,
            @PageableDefault(size = 20, sort = "name") Pageable pageable
    ) {
        var pageRequest = WebPageMapper.toPageRequest(pageable, ALLOWED_SORT_FIELDS);
        var result = searchAssetsUseCase.search(type, status, criticality, location, pageRequest);
        return new PageResult<>(result.content().stream().toList(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @GetMapping("/{assetId}")
    public AssetResponse getById(@PathVariable UUID assetId) {
        return getAssetByIdUseCase.getById(assetId);
    }

    @PatchMapping("/{assetId}")
    public AssetResponse update(@PathVariable UUID assetId, @Valid @RequestBody AssetUpdateRequest request) {
        return updateAssetUseCase.update(assetId, AssetWebMapper.toUpdateCommand(request));
    }

    @PostMapping("/{assetId}/decommission")
    public AssetResponse decommission(@PathVariable UUID assetId) {
        return decommissionAssetUseCase.decommission(assetId);
    }
}
