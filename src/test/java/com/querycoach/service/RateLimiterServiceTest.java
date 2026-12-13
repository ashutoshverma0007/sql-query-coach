package com.querycoach.service;

import com.querycoach.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimiterServiceTest {

    @Test
    void allowsAiRequestsUpToLimitAndBlocksExcess() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        RateLimiterService limiter = new RateLimiterService(3, 10, 60, clock);

        assertDoesNotThrow(() -> limiter.checkAiLimit("192.168.1.10"));
        assertDoesNotThrow(() -> limiter.checkAiLimit("192.168.1.10"));
        assertDoesNotThrow(() -> limiter.checkAiLimit("192.168.1.10"));

        assertThrows(RateLimitExceededException.class, () -> limiter.checkAiLimit("192.168.1.10"));
    }

    @Test
    void appliesMoreGenerousLimitToRunEndpointIndependentlyFromAiLimit() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        RateLimiterService limiter = new RateLimiterService(1, 3, 60, clock);

        // Exhaust AI limit for this IP
        assertDoesNotThrow(() -> limiter.checkAiLimit("10.0.0.1"));
        assertThrows(RateLimitExceededException.class, () -> limiter.checkAiLimit("10.0.0.1"));

        // Run endpoint still allows up to 3 requests for the same IP
        assertDoesNotThrow(() -> limiter.checkRunLimit("10.0.0.1"));
        assertDoesNotThrow(() -> limiter.checkRunLimit("10.0.0.1"));
        assertDoesNotThrow(() -> limiter.checkRunLimit("10.0.0.1"));
        assertThrows(RateLimitExceededException.class, () -> limiter.checkRunLimit("10.0.0.1"));
    }

    @Test
    void tracksDifferentIpAddressesIndependently() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        RateLimiterService limiter = new RateLimiterService(1, 5, 60, clock);

        assertDoesNotThrow(() -> limiter.checkAiLimit("10.0.0.1"));
        assertThrows(RateLimitExceededException.class, () -> limiter.checkAiLimit("10.0.0.1"));

        assertDoesNotThrow(() -> limiter.checkAiLimit("10.0.0.2"));
    }

    @Test
    void allowsRequestsAgainAfterWindowExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        RateLimiterService limiter = new RateLimiterService(2, 5, 60, clock);

        limiter.checkAiLimit("10.0.0.5");
        limiter.checkAiLimit("10.0.0.5");
        assertThrows(RateLimitExceededException.class, () -> limiter.checkAiLimit("10.0.0.5"));

        clock.advanceSeconds(61);

        assertDoesNotThrow(() -> limiter.checkAiLimit("10.0.0.5"));
    }

    @Test
    void cleanupIdleEntriesRemovesExpiredBucketsAndKeepsActiveOnes() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        RateLimiterService limiter = new RateLimiterService(5, 10, 60, clock);

        limiter.checkAiLimit("10.0.0.1");
        limiter.checkRunLimit("10.0.0.2");
        assertEquals(2, limiter.trackedBucketCount());

        // Advance 40s and make a fresh request from a third IP
        clock.advanceSeconds(40);
        limiter.checkAiLimit("10.0.0.3");
        assertEquals(3, limiter.trackedBucketCount());

        // Advance another 25s (total 65s for first two IPs, 25s for third IP)
        clock.advanceSeconds(25);
        int removed = limiter.cleanupIdleEntries();

        assertEquals(2, removed);
        assertEquals(1, limiter.trackedBucketCount());

        // Advance past window for the third IP as well
        clock.advanceSeconds(40);
        assertEquals(1, limiter.cleanupIdleEntries());
        assertEquals(0, limiter.trackedBucketCount());
    }

    /**
     * Simple controllable Clock for deterministic unit tests without Thread.sleep.
     */
    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
