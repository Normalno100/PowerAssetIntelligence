package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.RiskAssessmentResponse;
import java.util.UUID;

/**
 * Input port for retrieving the latest risk assessment for an asset.
 */
public interface GetLatestRiskAssessmentUseCase {
    RiskAssessmentResponse getLatest(UUID assetId);
}
