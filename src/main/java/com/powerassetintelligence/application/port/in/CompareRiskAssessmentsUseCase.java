package com.powerassetintelligence.application.port.in;

import com.powerassetintelligence.application.dto.RiskAssessmentComparisonResponse;
import java.util.UUID;

/**
 * Input port for comparing latest risk assessments for an asset.
 */
public interface CompareRiskAssessmentsUseCase {
    RiskAssessmentComparisonResponse compareLatest(UUID assetId);
}
