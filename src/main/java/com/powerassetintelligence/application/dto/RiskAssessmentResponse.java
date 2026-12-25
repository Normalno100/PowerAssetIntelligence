package com.powerassetintelligence.application.dto;

import com.powerassetintelligence.domain.model.RiskLevel;
import com.powerassetintelligence.domain.model.ScoringSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskAssessmentResponse(
        UUID id,
        UUID assetId,
        Instant assessedAt,
        BigDecimal riskScore,
        RiskLevel riskLevel,
        List<RiskFactorResponse> riskFactors,
        List<String> recommendations,
        String modelVersion,
        String explanation,
        Instant createdAt,
        RiskAssessmentSnapshotResponse snapshot,
        ScoringSource scoringSource
) {
}
