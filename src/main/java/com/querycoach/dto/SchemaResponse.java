package com.querycoach.dto;

import java.util.List;

/**
 * Metadata-only view of the PostgreSQL public schema for the UI and LLM.
 */
public record SchemaResponse(
        List<TableSchema> tables,
        List<ForeignKeySchema> foreignKeys
) {
    public record TableSchema(String name, List<ColumnSchema> columns) {
    }

    public record ColumnSchema(String name, String type, boolean nullable) {
    }

    public record ForeignKeySchema(
            String sourceTable,
            String sourceColumn,
            String targetTable,
            String targetColumn
    ) {
    }
}
