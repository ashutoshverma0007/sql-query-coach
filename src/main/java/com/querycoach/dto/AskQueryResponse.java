package com.querycoach.dto;

import java.util.List;

/**
 * Response body for POST /api/query/ask containing the generated SQL,
 * step-by-step explanation, and safe query execution results.
 */
public record AskQueryResponse(
        String sql,
        String explanation,
        List<String> columns,
        List<List<Object>> rows,
        int rowCount,
        boolean truncated
) {
}
