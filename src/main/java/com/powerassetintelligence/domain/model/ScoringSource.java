package com.powerassetintelligence.domain.model;

/**
 * Identifies which scoring path produced a risk assessment.
 */
public enum ScoringSource {
    /** Prediction produced by the ML model. */
    ML,
    /** Deterministic rule-based scoring without ML fallback involvement. */
    RULES,
    /** Rule-based scoring used as a fallback because ML was unavailable. */
    ML_FALLBACK
}
