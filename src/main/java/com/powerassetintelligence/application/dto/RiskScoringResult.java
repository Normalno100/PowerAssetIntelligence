package com.powerassetintelligence.application.dto;

import com.powerassetintelligence.domain.model.RiskLevel;
import com.powerassetintelligence.domain.model.ScoringSource;
import java.math.BigDecimal;
import java.util.List;

/**
 * Result of a deterministic risk scoring pass.
 * <p>
 * This record contains only the numeric and structured scoring output.
 * Human-readable explanations and recommendations are generated separately
 * via {@link com.powerassetintelligence.core.ai.RiskExplanationService} to enable different explanation strategies.
 * <p>
 * <pre>
 * Example:
 *   new RiskScoringResult(
 *       BigDecimal.valueOf(82),
 *       RiskLevel.HIGH,
 *       List.of(factor1, factor2)
 *   )
 * </pre>
 *
 * @see com.powerassetintelligence.core.ai.RiskExplanationService
 */
public record RiskScoringResult(

        /**
         * Numeric risk score, 0-100.
         */
        BigDecimal riskScore,

        /**
         * Risk level derived from score thresholds.
         */
        com.powerassetintelligence.domain.model.RiskLevel riskLevel,

        /**
         * Ordered list of contributing risk factors.
         */
        List<com.powerassetintelligence.domain.model.RiskFactor> riskFactors,

        /**
         * Identifies the scoring source: ML model, rule-based engine, or
         * fallback when ML was unavailable.
         */
        ScoringSource scoringSource
) {
    public RiskScoringResult(BigDecimal riskScore, com.powerassetintelligence.domain.model.RiskLevel riskLevel,
            List<com.powerassetintelligence.domain.model.RiskFactor> riskFactors) {
        this(riskScore, riskLevel, riskFactors, ScoringSource.RULES);
    }
}
