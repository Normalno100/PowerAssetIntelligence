package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.RiskAssessmentResponse;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import java.util.UUID;

/**
 * Input port for paginated retrieval of risk assessments by asset.
 */
public interface FindRiskAssessmentsByAssetUseCase {
    PageResult<RiskAssessmentResponse> findByAsset(UUID assetId, PageRequest pageRequest);
}
