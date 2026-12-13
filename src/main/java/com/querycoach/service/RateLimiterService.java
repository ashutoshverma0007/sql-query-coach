package com.querycoach.service;

import com.querycoach.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory sliding-window rate limiter keyed by endpoint tier + client IP address.
 * Supports periodic cleanup of idle IP entries so memory stays bounded.
 */
@Service
public class RateLimiterService {

    private static final int MAX_TRACKED_BUCKETS = 10_000;

    private final int aiMaxRequests;
    private final int runMaxRequests;
    private final int windowSeconds;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();

    @Autowired
    public RateLimiterService(
            @Value("${app.rate-limit.ai.max-requests:10}") int aiMaxRequests,
            @Value("${app.rate-limit.run.max-requests:60}") int runMaxRequests,
            @Value("${app.rate-limit.window-seconds:60}") int windowSeconds) {
        this(aiMaxRequests, runMaxRequests, windowSeconds, Clock.systemUTC());
    }

    public RateLimiterService(int aiMaxRequests, int runMaxRequests, int windowSeconds, Clock clock) {
        this.aiMaxRequests = aiMaxRequests;
        this.runMaxRequests = runMaxRequests;
        this.windowSeconds = windowSeconds;
        this.clock = clock;
    }

    /**
     * Enforces the stricter AI rate limit on /api/query/ask and /api/query/check.
     */
    public void checkAiLimit(String clientIp) {
        checkAllowed("ai:" + normalizeIp(clientIp), aiMaxRequests);
    }

    /**
     * Enforces the more generous rate limit on /api/query/run.
     */
    public void checkRunLimit(String clientIp) {
        checkAllowed("run:" + normalizeIp(clientIp), runMaxRequests);
    }

    /**
     * Checks whether the given bucket key is within maxRequests in the current sliding window.
     */
    public void checkAllowed(String bucketKey, int maxRequests) {
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(windowSeconds);

        if (requestTimestamps.size() > MAX_TRACKED_BUCKETS) {
            cleanupIdleEntries();
        }

        requestTimestamps.compute(bucketKey, (k, existing) -> {
            Deque<Instant> timestamps = (existing != null) ? existing : new ArrayDeque<>();
            evictExpired(timestamps, cutoff);

            if (timestamps.size() >= maxRequests) {
                throw new RateLimitExceededException(
                        "Rate limit exceeded: max " + maxRequests + " requests per "
                                + windowSeconds + " seconds. Please wait and try again."
                );
            }

            timestamps.addLast(now);
            return timestamps;
        });
    }

    /**
     * Periodically removes expired timestamps and deletes idle IP buckets so memory
     * does not grow unbounded over time.
     *
     * @return number of idle buckets removed
     */
    @Scheduled(fixedDelayString = "${app.rate-limit.cleanup-interval-ms:60000}")
    public int cleanupIdleEntries() {
        Instant cutoff = clock.instant().minusSeconds(windowSeconds);
        AtomicInteger removed = new AtomicInteger(0);

        for (String key : requestTimestamps.keySet()) {
            requestTimestamps.computeIfPresent(key, (k, timestamps) -> {
                evictExpired(timestamps, cutoff);
                if (timestamps.isEmpty()) {
                    removed.incrementAndGet();
                    return null;
                }
                return timestamps;
            });
        }

        return removed.get();
    }

    public int trackedBucketCount() {
        return requestTimestamps.size();
    }

    private void evictExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.pollFirst();
        }
    }

    private String normalizeIp(String clientIp) {
        return (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
    }
}
