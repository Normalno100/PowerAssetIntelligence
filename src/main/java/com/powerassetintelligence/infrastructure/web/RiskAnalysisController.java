package com.powerassetintelligence.infrastructure.web;

import com.powerassetintelligence.application.dto.RiskAssessmentComparisonResponse;
import com.powerassetintelligence.application.dto.RiskAssessmentDetailsResponse;
import com.powerassetintelligence.application.dto.RiskAssessmentResponse;
import com.powerassetintelligence.application.dto.RiskTrendResponse;
import com.powerassetintelligence.application.port.in.AssessRiskUseCase;
import com.powerassetintelligence.application.port.in.GetLatestRiskAssessmentUseCase;
import com.powerassetintelligence.application.port.in.FindRiskAssessmentsByAssetUseCase;
import com.powerassetintelligence.application.port.in.FindTopRiskyAssetsUseCase;
import com.powerassetintelligence.application.port.in.GetRiskTrendUseCase;
import com.powerassetintelligence.application.port.in.CompareRiskAssessmentsUseCase;
import com.powerassetintelligence.application.port.out.PageRequest;
import com.powerassetintelligence.application.port.out.PageResult;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RiskAnalysisController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "assessedAt",
            "riskScore",
            "riskLevel",
            "modelVersion",
            "scoringSource",
            "createdAt"
    );

    private final AssessRiskUseCase assessRiskUseCase;
    private final GetLatestRiskAssessmentUseCase getLatestRiskAssessmentUseCase;
    private final FindRiskAssessmentsByAssetUseCase findRiskAssessmentsByAssetUseCase;
    private final FindTopRiskyAssetsUseCase findTopRiskyAssetsUseCase;
    private final GetRiskTrendUseCase getRiskTrendUseCase;
    private final CompareRiskAssessmentsUseCase compareRiskAssessmentsUseCase;

    public RiskAnalysisController(
            AssessRiskUseCase assessRiskUseCase,
            GetLatestRiskAssessmentUseCase getLatestRiskAssessmentUseCase,
            FindRiskAssessmentsByAssetUseCase findRiskAssessmentsByAssetUseCase,
            FindTopRiskyAssetsUseCase findTopRiskyAssetsUseCase,
            GetRiskTrendUseCase getRiskTrendUseCase,
            CompareRiskAssessmentsUseCase compareRiskAssessmentsUseCase
    ) {
        this.assessRiskUseCase = assessRiskUseCase;
        this.getLatestRiskAssessmentUseCase = getLatestRiskAssessmentUseCase;
        this.findRiskAssessmentsByAssetUseCase = findRiskAssessmentsByAssetUseCase;
        this.findTopRiskyAssetsUseCase = findTopRiskyAssetsUseCase;
        this.getRiskTrendUseCase = getRiskTrendUseCase;
        this.compareRiskAssessmentsUseCase = compareRiskAssessmentsUseCase;
    }

    @PostMapping("/assets/{assetId}/risk-assessments")
    public RiskAssessmentDetailsResponse createAssessment(@PathVariable UUID assetId) {
        return assessRiskUseCase.execute(assetId);
    }

    @GetMapping("/assets/{assetId}/risk-assessments/latest")
    public RiskAssessmentResponse getLatest(@PathVariable UUID assetId) {
        return getLatestRiskAssessmentUseCase.getLatest(assetId);
    }

    @GetMapping("/assets/{assetId}/risk-assessments/latest/comparison")
    public RiskAssessmentComparisonResponse getLatestComparison(@PathVariable UUID assetId) {
        return compareRiskAssessmentsUseCase.compareLatest(assetId);
    }

    @GetMapping("/assets/{assetId}/risk-assessments")
    public PageResult<RiskAssessmentResponse> findByAsset(
            @PathVariable UUID assetId,
            @PageableDefault(size = 20, sort = "assessedAt") Pageable pageable
    ) {
        var pageRequest = WebPageMapper.toPageRequest(pageable, ALLOWED_SORT_FIELDS);
        var result = findRiskAssessmentsByAssetUseCase.findByAsset(assetId, pageRequest);
        return new PageResult<>(result.content().stream().toList(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @GetMapping("/risk-assessments/top-risky")
    public PageResult<RiskAssessmentResponse> findTopRisky(
            @PageableDefault(size = 20, sort = "riskScore", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        var pageRequest = WebPageMapper.toPageRequest(pageable, ALLOWED_SORT_FIELDS);
        var result = findTopRiskyAssetsUseCase.findTopRisky(pageRequest);
        return new PageResult<>(result.content().stream().toList(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @Validated
    @GetMapping("/assets/{assetId}/risk-assessments/trend")
    public RiskTrendResponse getRiskTrend(
            @PathVariable UUID assetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "limit", defaultValue = "20")
            @Min(1) @Max(100) int limit
    ) {
        return getRiskTrendUseCase.getTrend(assetId, limit);
    }
}
