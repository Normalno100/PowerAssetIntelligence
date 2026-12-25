-- Normalize legacy scoring_source values to the unified ScoringSource enum (ML, RULES, ML_FALLBACK).
UPDATE risk_assessments
SET scoring_source = 'RULES'
WHERE scoring_source = 'RULE_BASED' OR scoring_source IS NULL;

UPDATE risk_assessments
SET scoring_source = 'ML_FALLBACK'
WHERE scoring_source = 'FALLBACK';
