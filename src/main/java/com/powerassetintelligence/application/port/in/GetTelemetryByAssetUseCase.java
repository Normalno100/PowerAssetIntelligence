package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.TelemetryResponse;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import java.util.UUID;

/**
 * Input port for querying telemetry data by asset.
 */
public interface GetTelemetryByAssetUseCase {
    PageResult<TelemetryResponse> findByAsset(UUID assetId, PageRequest pageRequest);

    TelemetryResponse getLatest(UUID assetId);
}
