package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.AssetResponse;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import com.powerassetintelligence.domain.model.AssetCriticality;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;

/**
 * Input port for searching assets with filters.
 */
public interface SearchAssetsUseCase {
    PageResult<AssetResponse> search(
            AssetType type,
            AssetStatus status,
            AssetCriticality criticality,
            String location,
            PageRequest pageRequest
    );
}
