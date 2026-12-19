package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.AssetResponse;
import java.util.UUID;

/**
 * Input port for decommissioning an asset.
 */
public interface DecommissionAssetUseCase {
    AssetResponse decommission(UUID assetId);
}
