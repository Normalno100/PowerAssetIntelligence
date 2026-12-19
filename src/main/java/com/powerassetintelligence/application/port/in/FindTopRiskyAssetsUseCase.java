package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.RiskAssessmentResponse;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;

/**
 * Input port for retrieving the top risky assets.
 */
public interface FindTopRiskyAssetsUseCase {
    PageResult<RiskAssessmentResponse> findTopRisky(PageRequest pageRequest);
}
