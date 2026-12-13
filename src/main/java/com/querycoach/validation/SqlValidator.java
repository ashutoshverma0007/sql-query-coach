package com.querycoach.validation;

import com.querycoach.exception.InvalidSqlException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates student- and LLM-generated SQL before execution.
 * Enforces that every query is a single read-only SELECT statement
 * without comments, DDL/DML keywords, SELECT ... INTO, or dangerous PostgreSQL functions.
 */
@Component
public class SqlValidator {

    private static final Pattern STARTS_WITH_SELECT =
            Pattern.compile("^SELECT\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern DOLLAR_QUOTE_PATTERN =
            Pattern.compile("\\$[A-Za-z0-9_]*\\$");

    // Mutating, DDL, transaction-control, and SELECT ... INTO keywords
    private static final List<String> FORBIDDEN_KEYWORDS = List.of(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "TRUNCATE",
            "CREATE", "REPLACE", "MERGE", "GRANT", "REVOKE", "INTO",
            "COPY", "EXECUTE", "EXEC", "CALL", "DO", "SET", "RESET",
            "SHOW", "EXPLAIN", "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT",
            "LOCK", "VACUUM", "ANALYZE", "CLUSTER", "PREPARE", "DEALLOCATE",
            "LISTEN", "NOTIFY", "LOAD", "IMPORT"
    );

    private static final Pattern FORBIDDEN_KEYWORD_PATTERN = Pattern.compile(
            "\\b(" + String.join("|", FORBIDDEN_KEYWORDS) + ")\\b",
            Pattern.CASE_INSENSITIVE
    );

    // PostgreSQL functions that can cause DoS, access server files, control backends, or open outbound connections
    private static final Pattern DANGEROUS_FUNCTION_PATTERN = Pattern.compile(
            "\\b(pg_sleep\\w*|pg_read_\\w*|pg_ls_\\w*|pg_stat_file|pg_write_file|"
                    + "pg_execute_server_program|pg_terminate_backend|pg_cancel_backend|"
                    + "pg_reload_conf|pg_rotate_logfile|dblink\\w*|"
                    + "lo_import|lo_export|lo_get|lo_put|set_config|query_to_xml)\\b",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Validates the incoming SQL string and returns a normalized single SELECT query
     * (trimmed, with at most one trailing semicolon stripped).
     *
     * @throws InvalidSqlException if any safety rule is violated
     */
    public String validate(String rawSql) {
        if (rawSql == null || rawSql.isBlank()) {
            throw new InvalidSqlException("SQL query must not be empty.");
        }

        String trimmed = rawSql.trim();

        // 1. Reject SQL comments (-- and /* ... */) anywhere so keywords cannot be hidden
        if (trimmed.contains("--") || trimmed.contains("/*") || trimmed.contains("*/")) {
            throw new InvalidSqlException("SQL comments (-- or /* */) are not allowed.");
        }

        // 2. Reject PostgreSQL dollar-quoted strings ($$...$$)
        if (DOLLAR_QUOTE_PATTERN.matcher(trimmed).find()) {
            throw new InvalidSqlException("Dollar-quoted strings are not allowed.");
        }

        // 3. Allow at most one optional trailing semicolon; reject any other semicolon
        String withoutTrailingSemicolon = stripSingleTrailingSemicolon(trimmed);
        if (withoutTrailingSemicolon.isBlank()) {
            throw new InvalidSqlException("SQL query must not be empty.");
        }
        if (withoutTrailingSemicolon.contains(";")) {
            throw new InvalidSqlException("Multiple SQL statements are not allowed.");
        }

        // 4. Mask single-quoted string literals so text filters like 'drop' do not false-trigger
        String maskedSql = maskStringLiterals(withoutTrailingSemicolon);

        // 5. Require the query to start with SELECT
        if (!STARTS_WITH_SELECT.matcher(maskedSql.trim()).find()) {
            throw new InvalidSqlException("Only a single SELECT statement is allowed.");
        }

        // 6. Reject forbidden DML/DDL/admin keywords and SELECT ... INTO
        Matcher keywordMatcher = FORBIDDEN_KEYWORD_PATTERN.matcher(maskedSql);
        if (keywordMatcher.find()) {
            String keyword = keywordMatcher.group(1).toUpperCase();
            throw new InvalidSqlException("Forbidden SQL keyword detected: " + keyword);
        }

        // 7. Reject dangerous PostgreSQL functions (DoS, file access, backend control, network)
        Matcher functionMatcher = DANGEROUS_FUNCTION_PATTERN.matcher(maskedSql);
        if (functionMatcher.find()) {
            String functionName = functionMatcher.group(1).toLowerCase();
            throw new InvalidSqlException("Dangerous SQL function is not allowed: " + functionName);
        }

        return withoutTrailingSemicolon;
    }

    private String stripSingleTrailingSemicolon(String sql) {
        if (sql.endsWith(";")) {
            return sql.substring(0, sql.length() - 1).trim();
        }
        return sql;
    }

    /**
     * Replaces the contents of single-quoted string literals with empty quotes ('')
     * while respecting escaped single quotes (''). Throws if a quote is left unclosed.
     */
    private String maskStringLiterals(String sql) {
        StringBuilder result = new StringBuilder(sql.length());
        boolean inLiteral = false;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\'') {
                if (inLiteral && i + 1 < sql.length() && sql.charAt(i + 1) == '\'') {
                    // Escaped single quote ('') inside a string literal: stay inside literal
                    i++;
                } else {
                    inLiteral = !inLiteral;
                    if (inLiteral) {
                        result.append("''");
                    }
                }
            } else if (!inLiteral) {
                result.append(c);
            }
        }

        if (inLiteral) {
            throw new InvalidSqlException("Unclosed string literal in SQL query.");
        }

        return result.toString();
    }
}
