package com.powerassetintelligence.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void allowsAttemptsUpToMaxWithinWindow() {
        MutableClock clock = new MutableClock(START);
        LoginRateLimiter limiter = new LoginRateLimiter(3, Duration.ofMinutes(1), clock);

        assertTrue(limiter.tryAcquire("client-a").allowed());
        assertTrue(limiter.tryAcquire("client-a").allowed());
        assertTrue(limiter.tryAcquire("client-a").allowed());

        LoginRateLimiter.Result rejected = limiter.tryAcquire("client-a");
        assertFalse(rejected.allowed());
        assertEquals(60, rejected.retryAfterSeconds());
    }

    @Test
    void allowsAttemptsAgainAfterWindowSlides() {
        MutableClock clock = new MutableClock(START);
        LoginRateLimiter limiter = new LoginRateLimiter(2, Duration.ofMinutes(1), clock);

        assertTrue(limiter.tryAcquire("client-a").allowed());
        assertTrue(limiter.tryAcquire("client-a").allowed());
        assertFalse(limiter.tryAcquire("client-a").allowed());

        clock.advance(Duration.ofSeconds(30));
        LoginRateLimiter.Result halfway = limiter.tryAcquire("client-a");
        assertFalse(halfway.allowed());
        assertEquals(30, halfway.retryAfterSeconds());

        clock.advance(Duration.ofSeconds(30));
        assertTrue(limiter.tryAcquire("client-a").allowed());
    }

    @Test
    void isolatesClientsFromEachOther() {
        MutableClock clock = new MutableClock(START);
        LoginRateLimiter limiter = new LoginRateLimiter(1, Duration.ofMinutes(1), clock);

        assertTrue(limiter.tryAcquire("client-a").allowed());
        assertFalse(limiter.tryAcquire("client-a").allowed());
        assertTrue(limiter.tryAcquire("client-b").allowed());
    }

    @Test
    void roundsRetryAfterUpToWholeSeconds() {
        MutableClock clock = new MutableClock(START);
        LoginRateLimiter limiter = new LoginRateLimiter(1, Duration.ofMinutes(1), clock);

        assertTrue(limiter.tryAcquire("client-a").allowed());
        clock.advance(Duration.ofMillis(59_500));

        LoginRateLimiter.Result rejected = limiter.tryAcquire("client-a");
        assertFalse(rejected.allowed());
        assertEquals(1, rejected.retryAfterSeconds());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class,
                () -> new LoginRateLimiter(0, Duration.ofMinutes(1), Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class,
                () -> new LoginRateLimiter(-1, Duration.ofMinutes(1), Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class,
                () -> new LoginRateLimiter(1, Duration.ZERO, Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class,
                () -> new LoginRateLimiter(1, Duration.ofSeconds(-1), Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class,
                () -> new LoginRateLimiter(1, null, Clock.systemUTC()));
        assertThrows(NullPointerException.class,
                () -> new LoginRateLimiter(1, Duration.ofMinutes(1), null));
    }

    @Test
    void rejectsNullClientKey() {
        LoginRateLimiter limiter = new LoginRateLimiter(1, Duration.ofMinutes(1), Clock.systemUTC());

        assertThrows(NullPointerException.class, () -> limiter.tryAcquire(null));
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            this.instant = this.instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
