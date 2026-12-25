package com.powerassetintelligence.application.service;

import com.powerassetintelligence.application.dto.RiskAssessmentDetailsResponse;
import com.powerassetintelligence.application.dto.RiskAssessmentResponse;
import com.powerassetintelligence.application.dto.RiskAssessmentSnapshotResponse;
import com.powerassetintelligence.application.dto.RiskFactorResponse;
import com.powerassetintelligence.application.dto.RiskFeaturesResponse;
import com.powerassetintelligence.application.port.in.AssessRiskUseCase;
import com.powerassetintelligence.application.port.in.GetLatestRiskAssessmentUseCase;
import com.powerassetintelligence.application.port.in.FindRiskAssessmentsByAssetUseCase;
import com.powerassetintelligence.application.port.in.FindTopRiskyAssetsUseCase;
import com.powerassetintelligence.application.port.out.AssetRepositoryPort;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import com.powerassetintelligence.application.port.out.RiskAssessmentRepositoryPort;
import com.powerassetintelligence.domain.model.RiskFeatures;
import com.powerassetintelligence.application.dto.RiskScoringResult;
import com.powerassetintelligence.core.ai.CoreRiskScoringPort;
import com.powerassetintelligence.domain.model.RiskAssessmentSnapshot;
import com.powerassetintelligence.core.ai.RiskExplanationResult;
import com.powerassetintelligence.core.ai.RiskExplanationService;
import com.powerassetintelligence.domain.model.Asset;
import com.powerassetintelligence.domain.model.RiskAssessment;
import com.powerassetintelligence.domain.model.ScoringSource;
import com.powerassetintelligence.application.util.RiskFeaturesExtractor;
import com.powerassetintelligence.application.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RiskAnalysisService
        implements AssessRiskUseCase,
                   GetLatestRiskAssessmentUseCase,
                   FindRiskAssessmentsByAssetUseCase,
                   FindTopRiskyAssetsUseCase {

    private final AssetRepositoryPort assetRepository;
    private final RiskFeaturesExtractor riskFeaturesExtractor;
    private final RiskAssessmentRepositoryPort riskAssessmentRepository;
    private final CoreRiskScoringPort riskEngine;
    private final RiskExplanationService riskExplanationService;
    private final java.time.Clock clock;

    public RiskAnalysisService(
            AssetRepositoryPort assetRepository,
            RiskFeaturesExtractor riskFeaturesExtractor,
            RiskAssessmentRepositoryPort riskAssessmentRepository,
            CoreRiskScoringPort riskEngine,
            RiskExplanationService riskExplanationService,
            java.time.Clock clock
    ) {
        this.assetRepository = assetRepository;
        this.riskFeaturesExtractor = riskFeaturesExtractor;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.riskEngine = riskEngine;
        this.riskExplanationService = riskExplanationService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RiskAssessmentDetailsResponse execute(UUID assetId) {
        return assess(assetId);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskAssessmentDetailsResponse assess(UUID assetId) {
        Asset asset = assetRepository.findById(assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Asset not found: " + assetId));
        RiskFeaturesExtractor.ExtractResult extractResult = riskFeaturesExtractor.extractWithSnapshot(asset);
        RiskFeatures features = extractResult.features();
        RiskAssessmentSnapshot snapshot = extractResult.snapshot();

        // Phase 1: Deterministic scoring (with ML + fallback)
        RiskScoringResult scoringResult = riskEngine.score(features);
        ScoringSource scoringSource = scoringResult.scoringSource() != null
                ? scoringResult.scoringSource()
                : ScoringSource.RULES;

        // Phase 2: Explanation generation (strategy can be swapped)
        RiskExplanationResult explanationResult = riskExplanationService.explain(scoringResult, features);

        RiskAssessment assessment = new RiskAssessment(
                UUID.randomUUID(),
                asset.getId(),
                Instant.now(clock),
                scoringResult.riskScore(),
                scoringResult.riskLevel(),
                scoringResult.riskFactors(),
                explanationResult.recommendations(),
                explanationResult.modelVersion(),
                explanationResult.explanation(),
                null,
                snapshot,
                scoringSource
        );
        return new RiskAssessmentDetailsResponse(
                toResponse(riskAssessmentRepository.save(assessment)),
                toFeaturesResponse(features)
        );
    }

    @Override
    public RiskAssessmentResponse getLatest(UUID assetId) {
        assetRepository.findById(assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Asset not found: " + assetId));
        return riskAssessmentRepository.findFirstByAssetIdOrderByAssessedAtDesc(assetId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Risk assessment not found for asset: " + assetId));
    }

    @Override
    public PageResult<RiskAssessmentResponse> findByAsset(UUID assetId, PageRequest pageRequest) {
        assetRepository.findById(assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Asset not found: " + assetId));
        var result = riskAssessmentRepository.findByAssetId(assetId, pageRequest);
        var content = result.content().stream().map(this::toResponse).toList();
        return new PageResult<>(content, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @Override
    public PageResult<RiskAssessmentResponse> findTopRisky(PageRequest pageRequest) {
        var result = riskAssessmentRepository.findAll(pageRequest);
        var content = result.content().stream().map(this::toResponse).toList();
        return new PageResult<>(content, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    private RiskAssessmentResponse toResponse(RiskAssessment assessment) {
        return new RiskAssessmentResponse(
                assessment.id(),
                assessment.assetId(),
                assessment.assessedAt(),
                assessment.riskScore(),
                assessment.riskLevel(),
                assessment.riskFactors().stream()
                        .map(RiskFactorResponse::from)
                        .toList(),
                assessment.recommendations(),
                assessment.modelVersion(),
                assessment.explanation(),
                assessment.createdAt(),
                RiskAssessmentSnapshotResponse.from(assessment.snapshot()),
                assessment.scoringSource()
        );
    }

    private RiskFeaturesResponse toFeaturesResponse(RiskFeatures features) {
        return new RiskFeaturesResponse(
                features.assetId(),
                features.assetType(),
                features.assetStatus(),
                features.criticality(),
                features.assetAgeYears(),
                features.latestTemperatureCelsius(),
                features.latestLoadPercent(),
                features.latestOverheatingCount(),
                features.repairsLastYear(),
                features.averageTemperatureCelsius(),
                features.maxTemperatureCelsius(),
                features.averageLoadPercent(),
                features.maxLoadPercent(),
                features.overheatingEventsLast24Hours(),
                features.temperatureTrendCelsiusPerHour(),
                features.loadTrendPercentPerHour()
        );
    }
}
