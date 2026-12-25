package com.powerassetintelligence.unit.ai.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.powerassetintelligence.domain.model.RiskFactor;
import com.powerassetintelligence.domain.model.RiskFactorSeverity;
import com.powerassetintelligence.domain.model.RiskFeatures;
import com.powerassetintelligence.core.ai.RiskRuleResult;
import com.powerassetintelligence.core.ai.rule.TemperatureTrendRiskRule;
import com.powerassetintelligence.domain.model.AssetCriticality;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TemperatureTrendRiskRuleTest {

    private final TemperatureTrendRiskRule rule = new TemperatureTrendRiskRule();

    @Test
    void evaluateShouldTriggerCriticalTrend() {
        RiskFeatures features = new RiskFeatures(
                java.util.UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(72.0), // latest >= 70
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                BigDecimal.valueOf(3.5), // trend >= 3.0
                null
        );

        Optional<RiskRuleResult> result = rule.evaluate(features);

        assertTrue(result.isPresent());
        assertEquals("CRITICAL_TEMPERATURE_TREND", result.get().ruleCode());
        RiskFactor factor = result.get().riskFactor();
        assertEquals(BigDecimal.valueOf(30), factor.contribution());
        assertEquals(RiskFactorSeverity.CRITICAL, factor.severity());
    }

    @Test
    void evaluateShouldTriggerHighTrend() {
        RiskFeatures features = new RiskFeatures(
                java.util.UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(76.0), // latest >= 65
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                BigDecimal.valueOf(2.5), // trend >= 2.0
                null
        );

        Optional<RiskRuleResult> result = rule.evaluate(features);

        assertTrue(result.isPresent());
        assertEquals("HIGH_TEMPERATURE_TREND", result.get().ruleCode());
        RiskFactor factor = result.get().riskFactor();
        assertEquals(BigDecimal.valueOf(22), factor.contribution());
        assertEquals(RiskFactorSeverity.HIGH, factor.severity());
    }

    @Test
    void evaluateShouldTriggerElevatedTrend() {
        RiskFeatures features = new RiskFeatures(
                java.util.UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(81.0), // latest >= 60
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                BigDecimal.valueOf(1.5), // trend >= 1.0
                null
        );

        Optional<RiskRuleResult> result = rule.evaluate(features);

        assertTrue(result.isPresent());
        assertEquals("ELEVATED_TEMPERATURE_TREND", result.get().ruleCode());
        RiskFactor factor = result.get().riskFactor();
        assertEquals(BigDecimal.valueOf(15), factor.contribution());
        assertEquals(RiskFactorSeverity.MEDIUM, factor.severity());
    }

    @Test
    void evaluateShouldNotTriggerWhenTrendBelowThreshold() {
        RiskFeatures features = new RiskFeatures(
                java.util.UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(90.0),
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                BigDecimal.valueOf(0.2), // < 0.3 noise threshold
                null
        );

        Optional<RiskRuleResult> result = rule.evaluate(features);

        assertTrue(result.isEmpty());
    }

    @Test
    void evaluateShouldNotTriggerWhenTrendIsNull() {
        RiskFeatures features = new RiskFeatures(
                java.util.UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(90.0),
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                null,
                null
        );

        Optional<RiskRuleResult> result = rule.evaluate(features);

        assertTrue(result.isEmpty());
    }

    // ===== Monotonic threshold matrix tests =====

    static Stream<Arguments> thresholdMatrix() {
        return Stream.of(
                Arguments.of("0.2", "90", null),                         // below noise threshold
                Arguments.of("0.3", "90", null),                         // noise threshold boundary
                Arguments.of("0.9", "90", null),                         // below MEDIUM trend
                Arguments.of("1.0", "59", null),                         // trend ok, temp too low
                Arguments.of("1.0", "60", "ELEVATED_TEMPERATURE_TREND"), // MEDIUM lower boundary
                Arguments.of("1.9", "90", "ELEVATED_TEMPERATURE_TREND"),
                Arguments.of("2.0", "64", "ELEVATED_TEMPERATURE_TREND"), // HIGH temp threshold missed, MEDIUM fits
                Arguments.of("2.0", "65", "HIGH_TEMPERATURE_TREND"),     // HIGH lower boundary
                Arguments.of("2.5", "72", "HIGH_TEMPERATURE_TREND"),     // regression: gap between HIGH/MEDIUM
                Arguments.of("2.9", "90", "HIGH_TEMPERATURE_TREND"),
                Arguments.of("3.0", "69", "HIGH_TEMPERATURE_TREND"),     // CRITICAL trend, temp below 70
                Arguments.of("3.0", "70", "CRITICAL_TEMPERATURE_TREND"), // CRITICAL lower boundary
                Arguments.of("3.5", "72", "CRITICAL_TEMPERATURE_TREND"),
                Arguments.of("3.5", "55", null)                          // high trend, temperature too low
        );
    }

    @ParameterizedTest(name = "trend={0} °C/h, temp={1} °C -> {2}")
    @MethodSource("thresholdMatrix")
    void evaluateShouldFollowMonotonicThresholdMatrix(String trend, String temperature, String expectedCode) {
        Optional<RiskRuleResult> result = rule.evaluate(features(
                new BigDecimal(temperature),
                new BigDecimal(trend)
        ));

        if (expectedCode == null) {
            assertTrue(result.isEmpty(), "Expected no trigger for trend=%s temp=%s".formatted(trend, temperature));
        } else {
            assertTrue(result.isPresent(), "Expected trigger for trend=%s temp=%s".formatted(trend, temperature));
            assertEquals(expectedCode, result.get().ruleCode());
        }
    }

    @Test
    void severityShouldBeMonotonicAcrossTrendAndTemperatureGrid() {
        List<BigDecimal> trends = List.of(
                new BigDecimal("0.2"),
                new BigDecimal("1.0"),
                new BigDecimal("1.9"),
                new BigDecimal("2.0"),
                new BigDecimal("2.9"),
                new BigDecimal("3.0"),
                new BigDecimal("4.0")
        );
        List<BigDecimal> temperatures = List.of(
                new BigDecimal("55"),
                new BigDecimal("59"),
                new BigDecimal("60"),
                new BigDecimal("64"),
                new BigDecimal("65"),
                new BigDecimal("69"),
                new BigDecimal("70"),
                new BigDecimal("80"),
                new BigDecimal("95")
        );

        int[][] ranks = new int[trends.size()][temperatures.size()];
        for (int i = 0; i < trends.size(); i++) {
            for (int j = 0; j < temperatures.size(); j++) {
                ranks[i][j] = severityRank(rule.evaluate(features(temperatures.get(j), trends.get(i))));
            }
        }

        // Increasing temperature must never decrease severity
        for (int i = 0; i < trends.size(); i++) {
            for (int j = 1; j < temperatures.size(); j++) {
                assertTrue(ranks[i][j] >= ranks[i][j - 1],
                        "Temperature decrease in severity at trend=%s, temp=%s -> %s"
                                .formatted(trends.get(i), temperatures.get(j - 1), temperatures.get(j)));
            }
        }

        // Increasing trend must never decrease severity
        for (int i = 1; i < trends.size(); i++) {
            for (int j = 0; j < temperatures.size(); j++) {
                assertTrue(ranks[i][j] >= ranks[i - 1][j],
                        "Trend decrease in severity at temp=%s, trend=%s -> %s"
                                .formatted(temperatures.get(j), trends.get(i - 1), trends.get(i)));
            }
        }
    }

    private static int severityRank(Optional<RiskRuleResult> result) {
        if (result.isEmpty()) {
            return 0;
        }
        return switch (result.get().riskFactor().severity()) {
            case LOW -> 0;
            case MEDIUM -> 1;
            case HIGH -> 2;
            case CRITICAL -> 3;
        };
    }

    private static RiskFeatures features(BigDecimal temperature, BigDecimal trend) {
        return new RiskFeatures(
                UUID.randomUUID(),
                AssetType.TRANSFORMER,
                AssetStatus.ACTIVE,
                AssetCriticality.HIGH,
                10,
                temperature,
                BigDecimal.valueOf(60.0),
                0,
                0L, null, null, null, null, 0L,
                trend,
                null
        );
    }
}
