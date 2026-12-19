package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.RiskTrendResponse;
import java.util.UUID;

/**
 * Input port for retrieving risk trend for an asset.
 */
public interface GetRiskTrendUseCase {
    RiskTrendResponse getTrend(UUID assetId, int limit);
}
