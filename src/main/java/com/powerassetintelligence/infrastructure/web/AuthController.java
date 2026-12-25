package com.powerassetintelligence.infrastructure.web;

import com.powerassetintelligence.infrastructure.security.JwtTokenProvider;
import com.powerassetintelligence.infrastructure.security.LoginRateLimiter;
import com.powerassetintelligence.infrastructure.web.dto.LoginRequest;
import com.powerassetintelligence.infrastructure.web.dto.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final String CLIENT_IP_HEADER = "X-Real-IP";
    private static final int MAX_CLIENT_KEY_LENGTH = 64;
    private static final int MAX_LOGGED_USERNAME_LENGTH = 128;

    private final JwtTokenProvider tokenProvider;
    private final LoginRateLimiter loginRateLimiter;
    private final boolean devLoginEnabled;
    private final String devUsername;
    private final String devPassword;

    public AuthController(JwtTokenProvider tokenProvider,
                          Environment environment,
                          LoginRateLimiter loginRateLimiter,
                          @Value("${security.jwt.dev-username:}") String devUsername,
                          @Value("${security.jwt.dev-password:}") String devPassword) {
        this.tokenProvider = tokenProvider;
        this.loginRateLimiter = loginRateLimiter;
        this.devLoginEnabled = environment.acceptsProfiles(Profiles.of("dev", "test"));
        this.devUsername = devUsername;
        this.devPassword = devPassword;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        String clientKey = resolveClientKey(httpRequest);
        LoginRateLimiter.Result rateLimit = loginRateLimiter.tryAcquire(clientKey);
        if (!rateLimit.allowed()) {
            log.warn("Login rate limit exceeded for client {}", clientKey);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, Long.toString(rateLimit.retryAfterSeconds()))
                    .build();
        }

        if (!devLoginEnabled || !devCredentialsMatch(request)) {
            log.warn("Failed login attempt for username='{}' from {}",
                    sanitizeForLog(request == null ? null : request.username()), clientKey);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(new LoginResponse(tokenProvider.generateToken(request.username())));
    }

    private boolean devCredentialsMatch(LoginRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            return false;
        }
        if (devUsername == null || devPassword == null
                || devUsername.isBlank() || devPassword.isBlank()) {
            return false;
        }
        return constantTimeEquals(devUsername, request.username())
                && constantTimeEquals(devPassword, request.password());
    }

    private static String resolveClientKey(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String realIp = request.getHeader(CLIENT_IP_HEADER);
        String key = realIp != null && !realIp.isBlank() ? realIp.trim() : request.getRemoteAddr();
        if (key == null || key.isBlank()) {
            return "unknown";
        }
        return key.length() > MAX_CLIENT_KEY_LENGTH ? key.substring(0, MAX_CLIENT_KEY_LENGTH) : key;
    }

    private static String sanitizeForLog(String value) {
        if (value == null) {
            return "<null>";
        }
        String sanitized = value.replaceAll("[\\r\\n\\t]", "_");
        return sanitized.length() > MAX_LOGGED_USERNAME_LENGTH
                ? sanitized.substring(0, MAX_LOGGED_USERNAME_LENGTH) + "..."
                : sanitized;
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}
