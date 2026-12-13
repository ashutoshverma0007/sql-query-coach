package com.querycoach.dto;

/**
 * Response body for POST /api/query/check ("Check my query" mode).
 */
public record CheckQueryResponse(
        boolean valid,
        String feedback,
        String suggestedSql
) {
}
