package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.AssetResponse;
import java.util.UUID;

/**
 * Input port for retrieving an asset by ID.
 */
public interface GetAssetByIdUseCase {
    AssetResponse getById(UUID assetId);
}
