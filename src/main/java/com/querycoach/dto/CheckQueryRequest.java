package com.querycoach.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/query/check ("Check my query" mode).
 * The question field is optional context for what the student intended to ask.
 */
public record CheckQueryRequest(
        @Size(max = 500, message = "Question must be 500 characters or fewer.")
        String question,
        @NotBlank(message = "SQL query must not be blank.")
        String sql
) {
}
