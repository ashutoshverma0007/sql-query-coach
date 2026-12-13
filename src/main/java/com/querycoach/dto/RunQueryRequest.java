package com.querycoach.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/query/run.
 */
public record RunQueryRequest(
        @NotBlank(message = "SQL query must not be blank.")
        String sql
) {
}
