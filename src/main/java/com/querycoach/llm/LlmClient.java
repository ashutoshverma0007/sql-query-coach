package com.querycoach.llm;

import com.querycoach.dto.CheckQueryResponse;
import com.querycoach.dto.LlmSqlResponse;

/**
 * Abstraction over the LLM provider so the service layer stays clean and easy to mock in unit tests.
 */
public interface LlmClient {

    /**
     * Generates a single PostgreSQL SELECT query and step-by-step explanation
     * from a database schema description and a student's plain-English question.
     */
    LlmSqlResponse generateSql(String schema, String question);

    /**
     * Reviews a student-written SQL query against the schema (and optional question)
     * and returns constructive feedback and an optional corrected SELECT query.
     */
    CheckQueryResponse checkSql(String schema, String question, String studentSql);
}
