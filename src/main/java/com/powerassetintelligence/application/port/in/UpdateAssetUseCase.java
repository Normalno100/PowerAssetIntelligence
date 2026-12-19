package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.AssetResponse;
import com.powerassetintelligence.application.dto.AssetUpdateCommand;
import java.util.UUID;

/**
 * Input port for updating an existing asset.
 */
public interface UpdateAssetUseCase {
    AssetResponse update(UUID assetId, AssetUpdateCommand command);
}
