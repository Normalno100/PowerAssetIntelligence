package com.powerassetintelligence.infrastructure.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.powerassetintelligence.infrastructure.security.JwtTokenProvider;
import com.powerassetintelligence.infrastructure.security.LoginRateLimiter;
import com.powerassetintelligence.infrastructure.web.dto.LoginRequest;
import com.powerassetintelligence.infrastructure.web.dto.LoginResponse;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthControllerTest {

    private static final String JWT_SECRET = "test-secret-with-at-least-32-characters-for-hmac";
    private static final String DEV_USERNAME = "admin";
    private static final String DEV_PASSWORD = "admin123";

    private final JwtTokenProvider tokenProvider = new JwtTokenProvider(JWT_SECRET, 60_000);
    private final LoginRateLimiter rateLimiter =
            new LoginRateLimiter(100, Duration.ofMinutes(1), Clock.systemUTC());

    private AuthController controller(MockEnvironment environment) {
        return new AuthController(tokenProvider, environment, rateLimiter, DEV_USERNAME, DEV_PASSWORD);
    }

    private static ResponseEntity<LoginResponse> login(AuthController controller, LoginRequest request) {
        return controller.login(request, new MockHttpServletRequest());
    }

    @Test
    void rejectsPlaceholderPasswordInSecuredProfile() {
        ResponseEntity<LoginResponse> response = login(
                controller(new MockEnvironment()),
                new LoginRequest(DEV_USERNAME, "placeholder"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsDevCredentialsWhenDevProfileIsInactive() {
        ResponseEntity<LoginResponse> response = login(
                controller(new MockEnvironment()),
                new LoginRequest(DEV_USERNAME, DEV_PASSWORD));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void acceptsConfiguredDevCredentialsInDevProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        ResponseEntity<LoginResponse> response = login(
                controller(environment),
                new LoginRequest(DEV_USERNAME, DEV_PASSWORD));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().token());
    }

    @Test
    void rejectsUnknownUsernameInDevProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        ResponseEntity<LoginResponse> response = login(
                controller(environment),
                new LoginRequest("someone-else", DEV_PASSWORD));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsWrongPasswordInDevProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        ResponseEntity<LoginResponse> response = login(
                controller(environment),
                new LoginRequest(DEV_USERNAME, "wrong-password"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsNullCredentialsWithoutThrowing() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        ResponseEntity<LoginResponse> response = login(
                controller(environment),
                new LoginRequest(null, null));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsLoginWhenConfiguredDevCredentialsAreBlank() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");
        AuthController controller = new AuthController(
                tokenProvider, environment, rateLimiter, " ", " ");

        ResponseEntity<LoginResponse> response = login(controller, new LoginRequest(" ", " "));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void rejectsWithTooManyRequestsAfterLimitExceeded() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");
        LoginRateLimiter limiter = new LoginRateLimiter(2, Duration.ofMinutes(1), Clock.systemUTC());
        AuthController controller = new AuthController(
                tokenProvider, environment, limiter, DEV_USERNAME, DEV_PASSWORD);
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.login(new LoginRequest(DEV_USERNAME, "wrong"), request).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.login(new LoginRequest(DEV_USERNAME, "wrong"), request).getStatusCode());

        ResponseEntity<LoginResponse> limited = controller.login(
                new LoginRequest(DEV_USERNAME, DEV_PASSWORD), request);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, limited.getStatusCode());
        String retryAfter = limited.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
        assertNotNull(retryAfter);
        assertTrue(Long.parseLong(retryAfter) > 0);
        assertNull(limited.getBody());
    }

    @Test
    void rateLimitIsAppliedPerClientAddress() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");
        LoginRateLimiter limiter = new LoginRateLimiter(1, Duration.ofMinutes(1), Clock.systemUTC());
        AuthController controller = new AuthController(
                tokenProvider, environment, limiter, DEV_USERNAME, DEV_PASSWORD);

        MockHttpServletRequest firstClient = new MockHttpServletRequest();
        firstClient.addHeader("X-Real-IP", "203.0.113.10");
        MockHttpServletRequest secondClient = new MockHttpServletRequest();
        secondClient.addHeader("X-Real-IP", "203.0.113.11");

        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.login(new LoginRequest(DEV_USERNAME, "wrong"), firstClient).getStatusCode());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                controller.login(new LoginRequest(DEV_USERNAME, "wrong"), firstClient).getStatusCode());
        assertEquals(HttpStatus.OK,
                controller.login(new LoginRequest(DEV_USERNAME, DEV_PASSWORD), secondClient).getStatusCode());
    }
}
