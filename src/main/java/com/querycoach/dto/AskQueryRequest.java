package com.querycoach.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/query/ask.
 */
public record AskQueryRequest(
        @NotBlank(message = "Question must not be blank.")
        @Size(max = 500, message = "Question must be 500 characters or fewer.")
        String question
) {
}
