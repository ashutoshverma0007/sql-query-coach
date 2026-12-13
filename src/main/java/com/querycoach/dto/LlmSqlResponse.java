package com.querycoach.dto;

/**
 * Strict JSON structure expected from the LLM when generating SQL.
 */
public record LlmSqlResponse(
        String sql,
        String explanation
) {
}
