package com.querycoach.service;

import com.querycoach.dto.SchemaResponse;
import com.querycoach.dto.SchemaResponse.ColumnSchema;
import com.querycoach.dto.SchemaResponse.ForeignKeySchema;
import com.querycoach.dto.SchemaResponse.TableSchema;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads ONLY PostgreSQL schema metadata (table names, column names/types, and foreign keys)
 * from information_schema. Never queries or exposes any table row data.
 */
@Service
public class SchemaService {

    private static final String COLUMNS_SQL = """
            SELECT table_name, column_name, data_type, is_nullable
            FROM information_schema.columns
            WHERE table_schema = 'public'
            ORDER BY table_name, ordinal_position
            """;

    private static final String FOREIGN_KEYS_SQL = """
            SELECT
                kcu.table_name AS source_table,
                kcu.column_name AS source_column,
                ccu.table_name AS target_table,
                ccu.column_name AS target_column
            FROM information_schema.table_constraints tc
            JOIN information_schema.key_column_usage kcu
              ON tc.constraint_name = kcu.constraint_name
             AND tc.table_schema = kcu.table_schema
            JOIN information_schema.constraint_column_usage ccu
              ON tc.constraint_name = ccu.constraint_name
             AND tc.table_schema = ccu.table_schema
            WHERE tc.constraint_type = 'FOREIGN KEY'
              AND tc.table_schema = 'public'
            ORDER BY kcu.table_name, kcu.column_name
            """;

    private final JdbcTemplate readOnlyJdbcTemplate;

    public SchemaService(@Qualifier("readOnlyJdbcTemplate") JdbcTemplate readOnlyJdbcTemplate) {
        this.readOnlyJdbcTemplate = readOnlyJdbcTemplate;
    }

    /**
     * Returns structured schema metadata for the GET /api/schema endpoint.
     */
    public SchemaResponse getSchema() {
        Map<String, List<ColumnSchema>> columnsByTable = new LinkedHashMap<>();

        readOnlyJdbcTemplate.query(COLUMNS_SQL, rs -> {
            String tableName = rs.getString("table_name");
            String columnName = rs.getString("column_name");
            String dataType = rs.getString("data_type");
            boolean nullable = "YES".equalsIgnoreCase(rs.getString("is_nullable"));

            columnsByTable
                    .computeIfAbsent(tableName, k -> new ArrayList<>())
                    .add(new ColumnSchema(columnName, dataType, nullable));
        });

        List<TableSchema> tables = columnsByTable.entrySet().stream()
                .map(entry -> new TableSchema(entry.getKey(), entry.getValue()))
                .toList();

        List<ForeignKeySchema> foreignKeys = readOnlyJdbcTemplate.query(
                FOREIGN_KEYS_SQL,
                (rs, rowNum) -> new ForeignKeySchema(
                        rs.getString("source_table"),
                        rs.getString("source_column"),
                        rs.getString("target_table"),
                        rs.getString("target_column")
                )
        );

        return new SchemaResponse(tables, foreignKeys);
    }

    /**
     * Builds a concise schema summary suitable for sending to the LLM.
     */
    public String getSchemaDescription() {
        SchemaResponse schema = getSchema();

        StringBuilder sb = new StringBuilder("PostgreSQL tables:\n");
        for (TableSchema table : schema.tables()) {
            List<String> colDescriptions = table.columns().stream()
                    .map(col -> col.name() + " " + col.type() + (col.nullable() ? " NULL" : " NOT NULL"))
                    .toList();
            sb.append("- ")
                    .append(table.name())
                    .append(" (")
                    .append(String.join(", ", colDescriptions))
                    .append(")\n");
        }

        if (!schema.foreignKeys().isEmpty()) {
            sb.append("\nForeign keys:\n");
            for (ForeignKeySchema fk : schema.foreignKeys()) {
                sb.append("- ")
                        .append(fk.sourceTable()).append(".").append(fk.sourceColumn())
                        .append(" -> ")
                        .append(fk.targetTable()).append(".").append(fk.targetColumn())
                        .append("\n");
            }
        }

        return sb.toString().trim();
    }
}
