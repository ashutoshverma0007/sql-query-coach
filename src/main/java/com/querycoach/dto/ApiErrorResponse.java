package com.querycoach.dto;

import java.time.Instant;

/**
 * Standard JSON error payload returned by GlobalExceptionHandler.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String message,
        Instant timestamp
) {
}
