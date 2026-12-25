package com.powerassetintelligence.infrastructure.web.error;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.powerassetintelligence.application.exception.BusinessValidationException;
import com.powerassetintelligence.application.exception.InvalidPageRequestException;
import com.powerassetintelligence.application.exception.ResourceNotFoundException;
import com.powerassetintelligence.infrastructure.ai.ml.MlServiceUnavailableException;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.kafka.KafkaException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private Logger logger;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void attachLogAppender() {
        logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        logger.addAppender(logAppender);
    }

    @AfterEach
    void detachLogAppender() {
        logger.detachAppender(logAppender);
    }

    private MockHttpServletRequest request(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    @Nested
    @DisplayName("generic 500 handler")
    class GenericHandlerTests {

        @Test
        @DisplayName("should hide internal exception message from the response")
        void shouldHideInternalMessage() {
            ResponseEntity<ProblemDetail> response = handler.handleGeneric(
                    new IllegalStateException("secret-token internal state"),
                    request("POST", "/api/v1/boom"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getTitle()).isEqualTo("Internal server error");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("An unexpected error occurred")
                    .doesNotContain("secret-token");
            assertThat(response.getBody().getInstance()).hasToString("/api/v1/boom");
        }

        @Test
        @DisplayName("should log the unhandled exception with its cause")
        void shouldLogUnhandledException() {
            handler.handleGeneric(
                    new IllegalStateException("secret-token internal state"),
                    request("GET", "/api/v1/assets"));

            assertThat(logAppender.list).hasSize(1);
            ILoggingEvent event = logAppender.list.get(0);
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage())
                    .contains("Unhandled exception for GET /api/v1/assets");
            assertThat(event.getThrowableProxy()).isNotNull();
            assertThat(event.getThrowableProxy().getMessage()).contains("secret-token internal state");
        }
    }

    @Nested
    @DisplayName("domain handlers")
    class DomainHandlerTests {

        @Test
        void shouldReturn404WithDomainMessageForNotFound() {
            ResponseEntity<ProblemDetail> response = handler.handleNotFound(
                    new ResourceNotFoundException("Asset not found: 123"),
                    request("GET", "/api/v1/assets/123"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody().getTitle()).isEqualTo("Resource not found");
            assertThat(response.getBody().getDetail()).isEqualTo("Asset not found: 123");
        }

        @Test
        void shouldReturn409WithDomainMessageForBusinessValidation() {
            ResponseEntity<ProblemDetail> response = handler.handleBusinessValidation(
                    new BusinessValidationException("Repair date cannot be before asset installation date"),
                    request("POST", "/api/v1/assets/123/maintenance"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody().getTitle()).isEqualTo("Business validation failed");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Repair date cannot be before asset installation date");
        }

        @Test
        void shouldReturn409WithoutLeakingSqlForDataIntegrityViolation() {
            ResponseEntity<ProblemDetail> response = handler.handleDataIntegrity(
                    new DataIntegrityViolationException("ERROR: duplicate key value violates unique constraint"),
                    request("POST", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody().getTitle()).isEqualTo("Data conflict");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Request conflicts with existing data")
                    .doesNotContain("duplicate key");
        }

        @Test
        void shouldReturn403ForAccessDenied() {
            ResponseEntity<ProblemDetail> response = handler.handleAccessDenied(
                    new AccessDeniedException("Access Denied"),
                    request("DELETE", "/api/v1/assets/123"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody().getTitle()).isEqualTo("Access denied");
            assertThat(response.getBody().getDetail()).isEqualTo("Access is denied");
        }
    }

    @Nested
    @DisplayName("infrastructure 503 handlers")
    class InfrastructureHandlerTests {

        @Test
        void shouldReturn503AndLogForKafkaFailure() {
            ResponseEntity<ProblemDetail> response = handler.handleKafka(
                    new KafkaException("Failed to publish telemetry message: broker down"),
                    request("POST", "/api/v1/telemetry"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody().getTitle()).isEqualTo("Kafka publish failed");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Telemetry stream is temporarily unavailable")
                    .doesNotContain("broker down");
            assertThat(logAppender.list).hasSize(1);
            assertThat(logAppender.list.get(0).getLevel()).isEqualTo(Level.ERROR);
            assertThat(logAppender.list.get(0).getFormattedMessage())
                    .contains("POST /api/v1/telemetry");
        }

        @Test
        void shouldReturn503AndLogForMlUnavailable() {
            ResponseEntity<ProblemDetail> response = handler.handleMlUnavailable(
                    new MlServiceUnavailableException("connection refused to ml-service:8000", null),
                    request("POST", "/api/v1/assets/123/risk-assessments"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody().getTitle()).isEqualTo("ML service unavailable");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("ML prediction service is temporarily unavailable")
                    .doesNotContain("ml-service:8000");
            assertThat(logAppender.list).hasSize(1);
            assertThat(logAppender.list.get(0).getLevel()).isEqualTo(Level.ERROR);
        }
    }

    @Nested
    @DisplayName("4xx request handlers")
    class RequestHandlerTests {

        @Test
        void shouldReturn400WithFieldErrorsForInvalidBody() {
            BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
            bindingResult.addError(new FieldError("request", "name", "must not be blank"));
            MethodArgumentNotValidException exception = new MethodArgumentNotValidException(null, bindingResult);

            ResponseEntity<ProblemDetail> response = handler.handleValidation(
                    exception, request("POST", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getTitle()).isEqualTo("Invalid request");
            assertThat(response.getBody().getDetail()).isEqualTo("Request validation failed");
            assertThat(response.getBody().getProperties()).containsKey("errors");
        }

        @Test
        void shouldReturn400WithFallbackForConstraintViolationWithoutMessages() {
            ResponseEntity<ProblemDetail> response = handler.handleConstraintViolation(
                    new ConstraintViolationException("internal details", Set.of()),
                    request("GET", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getDetail()).isEqualTo("Validation failed");
        }

        @Test
        void shouldReturn400WithoutLeakingSpringMessageForHandlerMethodValidation() {
            HandlerMethodValidationException exception =
                    org.mockito.Mockito.mock(HandlerMethodValidationException.class);
            ResponseEntity<ProblemDetail> response = handler.handleHandlerMethodValidation(
                    exception, request("GET", "/api/v1/assets/123/risk-assessments/trend"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getTitle()).isEqualTo("Invalid query parameter");
            assertThat(response.getBody().getDetail()).isEqualTo("Request validation failed");
        }

        @Test
        void shouldReturn400ForTypeMismatch() {
            ResponseEntity<ProblemDetail> response = handler.handleTypeMismatch(
                    new MethodArgumentTypeMismatchException("abc", Integer.class, "limit", null, null),
                    request("GET", "/api/v1/assets/123/risk-assessments/trend"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getTitle()).isEqualTo("Invalid query parameter");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Invalid value 'abc' for parameter 'limit'");
        }

        @Test
        void shouldReturn400ForInvalidPageRequest() {
            ResponseEntity<ProblemDetail> response = handler.handleInvalidPageRequest(
                    new InvalidPageRequestException("Unsupported sort field: bad"),
                    request("GET", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getTitle()).isEqualTo("Invalid query parameter");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Unsupported sort field: bad");
        }

        @Test
        void shouldReturn400ForMissingRequestParameter() {
            ResponseEntity<ProblemDetail> response = handler.handleMissingParameter(
                    new MissingServletRequestParameterException("assetId", "UUID"),
                    request("GET", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Required parameter 'assetId' is missing");
        }

        @Test
        void shouldReturn400WithoutLeakingParserDetailsForMalformedBody() {
            ResponseEntity<ProblemDetail> response = handler.handleUnreadableBody(
                    new HttpMessageNotReadableException("JSON parse error: unexpected token secret"),
                    request("POST", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getTitle()).isEqualTo("Malformed request");
            assertThat(response.getBody().getDetail())
                    .isEqualTo("Request body is missing or malformed")
                    .doesNotContain("secret");
        }

        @Test
        void shouldReturn405ForUnsupportedMethod() {
            ResponseEntity<ProblemDetail> response = handler.handleMethodNotSupported(
                    new HttpRequestMethodNotSupportedException("PATCH"),
                    request("PATCH", "/api/v1/assets/123"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
            assertThat(response.getBody().getTitle()).isEqualTo("Method not allowed");
        }

        @Test
        void shouldReturn415ForUnsupportedMediaType() {
            ResponseEntity<ProblemDetail> response = handler.handleMediaTypeNotSupported(
                    new HttpMediaTypeNotSupportedException("text/plain not supported"),
                    request("POST", "/api/v1/assets"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
            assertThat(response.getBody().getTitle()).isEqualTo("Unsupported media type");
        }

        @Test
        void shouldReturn404ForNoHandlerFound() {
            ResponseEntity<ProblemDetail> response = handler.handleNoHandler(
                    new NoHandlerFoundException("GET", "/api/v1/missing", new HttpHeaders()),
                    request("GET", "/api/v1/missing"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody().getTitle()).isEqualTo("Not found");
            assertThat(response.getBody().getDetail()).isEqualTo("No endpoint found for this request");
        }

        @Test
        void shouldReturn404ForNoResourceFound() {
            ResponseEntity<ProblemDetail> response = handler.handleNoHandler(
                    new NoResourceFoundException(HttpMethod.GET, "/api/v1/missing"),
                    request("GET", "/api/v1/missing"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody().getTitle()).isEqualTo("Not found");
        }
    }
}
