package com.querycoach.exception;

/**
 * Thrown when a client IP exceeds the allowed number of LLM requests within the rate-limit window.
 */
public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException(String message) {
        super(message);
    }
}
