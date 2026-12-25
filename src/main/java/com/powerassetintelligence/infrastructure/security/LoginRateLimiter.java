package com.powerassetintelligence.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * In-memory sliding-window limiter for login attempts keyed by client address.
 * <p>
 * This limiter is local to a single application instance. When the API is
 * scaled out, a shared storage (for example Redis) or an edge limiter must be
 * used instead.
 */
@Component
public class LoginRateLimiter {

    private static final int CLEANUP_INTERVAL = 256;

    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> attemptsByClient = new HashMap<>();
    private long callsSinceCleanup;

    @Autowired
    public LoginRateLimiter(
            @Value("${security.login-rate-limit.max-attempts:5}") int maxAttempts,
            @Value("${security.login-rate-limit.window-seconds:60}") long windowSeconds) {
        this(maxAttempts, Duration.ofSeconds(windowSeconds), Clock.systemUTC());
    }

    public LoginRateLimiter(int maxAttempts, Duration window, Clock clock) {
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("maxAttempts must be positive");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Registers a login attempt for the client or reports that the limit is
     * already exhausted.
     *
     * @param clientKey client identifier (for example client IP address)
     * @return whether the attempt is allowed and, if not, the number of seconds
     *         until the next attempt is allowed
     */
    public synchronized Result tryAcquire(String clientKey) {
        Objects.requireNonNull(clientKey, "clientKey must not be null");

        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        maybeCleanup(cutoff);

        Deque<Instant> attempts = attemptsByClient.computeIfAbsent(clientKey, key -> new ArrayDeque<>());
        pruneExpired(attempts, cutoff);

        if (attempts.size() >= maxAttempts) {
            Instant oldest = attempts.peekFirst();
            long retryAfterMillis = Duration.between(now, oldest.plus(window)).toMillis();
            long retryAfterSeconds = Math.max(1, (retryAfterMillis + 999) / 1000);
            return new Result(false, retryAfterSeconds);
        }

        attempts.addLast(now);
        return new Result(true, 0);
    }

    private void maybeCleanup(Instant cutoff) {
        callsSinceCleanup++;
        if (callsSinceCleanup < CLEANUP_INTERVAL) {
            return;
        }
        callsSinceCleanup = 0;
        Iterator<Map.Entry<String, Deque<Instant>>> iterator = attemptsByClient.entrySet().iterator();
        while (iterator.hasNext()) {
            Deque<Instant> attempts = iterator.next().getValue();
            pruneExpired(attempts, cutoff);
            if (attempts.isEmpty()) {
                iterator.remove();
            }
        }
    }

    private static void pruneExpired(Deque<Instant> attempts, Instant cutoff) {
        while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(cutoff)) {
            attempts.pollFirst();
        }
    }

    public record Result(boolean allowed, long retryAfterSeconds) {
    }
}
