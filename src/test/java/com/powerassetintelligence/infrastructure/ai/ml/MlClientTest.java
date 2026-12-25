package com.powerassetintelligence.infrastructure.ai.ml;

import com.powerassetintelligence.application.dto.RiskScoringResult;
import com.powerassetintelligence.domain.model.AssetStatus;
import com.powerassetintelligence.domain.model.AssetType;
import com.powerassetintelligence.domain.model.RiskFeatures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.mock.http.client.reactive.MockClientHttpResponse;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Unit tests for {@link MlClient} using direct method calls
 * (WebClient is not mocked — we test DTO mapping and fallback logic).
 */
class MlClientTest {

    private static final UUID TEST_ASSET_ID = UUID.randomUUID();

    private final MlClient client = new MlClient("http://ml-service:8000", "test-api-key", 3000);

    private RiskFeatures createTestFeatures() {
        return new RiskFeatures(
                TEST_ASSET_ID,
                AssetType.SUBSTATION,
                AssetStatus.ACTIVE,
                com.powerassetintelligence.domain.model.AssetCriticality.HIGH,
                10,
                BigDecimal.valueOf(45.5),
                BigDecimal.valueOf(72.0),
                3,
                2L,
                BigDecimal.valueOf(40.0),
                BigDecimal.valueOf(55.0),
                BigDecimal.valueOf(65.0),
                BigDecimal.valueOf(80.0),
                5L,
                BigDecimal.valueOf(2.5),
                BigDecimal.valueOf(1.2)
        );
    }

    @Nested
    @DisplayName("fallback() — circuit breaker / timeout / 5xx")
    class FallbackTests {

        @Test
        @DisplayName("should throw MlServiceUnavailableException with descriptive message")
        void shouldThrowMlServiceUnavailableException() {
            Exception timeoutEx = new org.springframework.web.reactive.function.client.WebClientResponseException(
                    504, "Gateway Timeout",
                    org.springframework.http.HttpHeaders.EMPTY,
                    new byte[0],
                    java.nio.charset.StandardCharsets.UTF_8);

            assertThatThrownBy(() -> client.fallback(createTestFeatures(), timeoutEx))
                    .isInstanceOf(MlServiceUnavailableException.class)
                    .hasMessageContaining("ML service unavailable")
                    .hasMessageContaining("Gateway Timeout");
        }

        @Test
        @DisplayName("should throw for CallNotPermittedException (circuit open)")
        void shouldThrowForCircuitOpen() {
            // Create a simple RuntimeException to simulate circuit open
            Exception cbEx = new RuntimeException("CircuitBreaker 'mlClient' is open");

            assertThatThrownBy(() -> client.fallback(createTestFeatures(), cbEx))
                    .isInstanceOf(MlServiceUnavailableException.class)
                    .hasMessageContaining("circuit open");
        }

        @Test
        @DisplayName("should throw for timeout exception")
        void shouldThrowForTimeout() {
            Exception timeoutEx = new java.util.concurrent.TimeoutException("Call timed out after 3000ms");

            assertThatThrownBy(() -> client.fallback(createTestFeatures(), timeoutEx))
                    .isInstanceOf(MlServiceUnavailableException.class)
                    .hasMessageContaining("timeout");
        }
    }

    @Nested
    @DisplayName("DTO mapping")
    class DtoMappingTests {

        @Test
        @DisplayName("should map ML response to RiskScoringResult correctly")
        void shouldMapMlResponseToScoringResult() {
            MlClient.MlPredictResponse response = new MlClient.MlPredictResponse(
                    TEST_ASSET_ID.toString(),
                    0.75f,
                    82,
                    "HIGH"
            );

            RiskScoringResult result = client.toScoringResult(response);

            assertThat(result.riskScore()).isEqualTo(BigDecimal.valueOf(82));
            assertThat(result.riskLevel()).isEqualTo(com.powerassetintelligence.domain.model.RiskLevel.HIGH);
            assertThat(result.riskFactors()).hasSize(1);
            assertThat(result.riskFactors().get(0).code()).isEqualTo("ml_failure_probability");
        }

        @Test
        @DisplayName("should map null/unknown risk_level to MEDIUM")
        void shouldMapNullRiskLevelToMedium() {
            MlClient.MlPredictResponse response = new MlClient.MlPredictResponse(
                    TEST_ASSET_ID.toString(),
                    0.3f,
                    30,
                    null
            );

            RiskScoringResult result = client.toScoringResult(response);

            assertThat(result.riskLevel()).isEqualTo(com.powerassetintelligence.domain.model.RiskLevel.MEDIUM);
        }

        @Test
        @DisplayName("should map empty risk_level to MEDIUM")
        void shouldMapEmptyRiskLevelToMedium() {
            MlClient.MlPredictResponse response = new MlClient.MlPredictResponse(
                    TEST_ASSET_ID.toString(),
                    0.3f,
                    30,
                    ""
            );

            RiskScoringResult result = client.toScoringResult(response);

            assertThat(result.riskLevel()).isEqualTo(com.powerassetintelligence.domain.model.RiskLevel.MEDIUM);
        }

        @Test
        @DisplayName("should handle null failure_probability")
        void shouldHandleNullFailureProbability() {
            MlClient.MlPredictResponse response = new MlClient.MlPredictResponse(
                    TEST_ASSET_ID.toString(),
                    null,
                    50,
                    "MEDIUM"
            );

            RiskScoringResult result = client.toScoringResult(response);

            assertThat(result.riskScore()).isEqualTo(BigDecimal.valueOf(50));
            assertThat(result.riskFactors().get(0).contribution().doubleValue()).isCloseTo(0.0, org.assertj.core.data.Percentage.withPercentage(0.001));
        }
    }

    @Nested
    @DisplayName("HTTP transport")
    class HttpTransportTests {

        private static final String ML_RESPONSE_BODY = "{\"asset_id\":\"" + TEST_ASSET_ID
                + "\",\"failure_probability\":0.75,\"risk_score\":82,\"risk_level\":\"HIGH\"}";

        @Test
        @DisplayName("should send X-API-Key header to the ML service")
        void shouldSendApiKeyHeader() {
            AtomicReference<String> receivedApiKey = new AtomicReference<>();
            ClientHttpConnector connector = (method, uri, requestCallback) -> {
                MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
                request.setWriteHandler(body -> body.then());
                return requestCallback.apply(request).then(Mono.fromSupplier(() -> {
                    receivedApiKey.set(request.getHeaders().getFirst("X-API-Key"));
                    MockClientHttpResponse response = new MockClientHttpResponse(HttpStatus.OK);
                    response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    response.setBody(ML_RESPONSE_BODY, StandardCharsets.UTF_8);
                    return response;
                }));
            };
            MlClient httpClient = new MlClient("http://ml-service:8000", "secret-key", 3000, connector);

            RiskScoringResult result = httpClient.predict(createTestFeatures());

            assertThat(receivedApiKey.get()).isEqualTo("secret-key");
            assertThat(result.riskScore()).isEqualTo(BigDecimal.valueOf(82));
            assertThat(result.riskLevel()).isEqualTo(com.powerassetintelligence.domain.model.RiskLevel.HIGH);
        }

        @Test
        @DisplayName("should fail fast when API key is blank")
        void shouldFailFastWhenApiKeyIsBlank() {
            assertThatThrownBy(() -> new MlClient("http://localhost:1", " ", 3000))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("app.ml.api-key");
        }

        @Test
        @DisplayName("should fail fast when timeout is not positive")
        void shouldFailFastWhenTimeoutIsNotPositive() {
            assertThatThrownBy(() -> new MlClient("http://localhost:1", "key", 0))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("app.ml.timeout-ms");
        }

        @Test
        @DisplayName("should abort the call when the ML service does not respond in time")
        @org.junit.jupiter.api.Timeout(10)
        void shouldAbortCallOnTimeout() {
            ClientHttpConnector neverRespondingConnector = (method, uri, requestCallback) -> {
                MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
                request.setWriteHandler(body -> body.then());
                return requestCallback.apply(request).then(Mono.never());
            };
            MlClient slowClient = new MlClient("http://ml-service:8000", "secret-key", 300, neverRespondingConnector);

            Throwable thrown = catchThrowable(() -> slowClient.predict(createTestFeatures()));

            Throwable rootCause = thrown;
            while (rootCause != null && rootCause.getCause() != null) {
                rootCause = rootCause.getCause();
            }
            assertThat(rootCause)
                    .isInstanceOf(TimeoutException.class)
                    .hasMessageContaining("300ms");
        }
    }
}
