package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.MaintenanceResponse;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import java.util.UUID;

/**
 * Input port for querying maintenance records by asset.
 */
public interface GetMaintenanceByAssetUseCase {
    PageResult<MaintenanceResponse> findByAsset(UUID assetId, PageRequest pageRequest);
}
