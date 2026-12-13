package com.querycoach.dto;

import java.util.List;

/**
 * Response body containing the executed SQL and its tabular results.
 * Rows use positional lists rather than maps so column order is preserved
 * and duplicate column names (e.g. e.id, d.id) do not overwrite each other.
 */
public record QueryResultResponse(
        String sql,
        List<String> columns,
        List<List<Object>> rows,
        int rowCount,
        boolean truncated
) {
}
