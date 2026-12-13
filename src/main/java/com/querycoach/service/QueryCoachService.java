package com.querycoach.service;

import com.querycoach.dto.AskQueryResponse;
import com.querycoach.dto.CheckQueryResponse;
import com.querycoach.dto.LlmSqlResponse;
import com.querycoach.dto.QueryResultResponse;
import com.querycoach.exception.InvalidSqlException;
import com.querycoach.llm.LlmClient;
import com.querycoach.validation.SqlValidator;
import org.springframework.stereotype.Service;

/**
 * Coordinates natural-language SQL generation (/ask) and SQL feedback (/check).
 * All LLM-generated SQL is treated as untrusted and must pass SqlValidator before execution.
 */
@Service
public class QueryCoachService {

    private final SchemaService schemaService;
    private final LlmClient llmClient;
    private final QueryExecutionService queryExecutionService;
    private final SqlValidator sqlValidator;

    public QueryCoachService(
            SchemaService schemaService,
            LlmClient llmClient,
            QueryExecutionService queryExecutionService,
            SqlValidator sqlValidator) {
        this.schemaService = schemaService;
        this.llmClient = llmClient;
        this.queryExecutionService = queryExecutionService;
        this.sqlValidator = sqlValidator;
    }

    public AskQueryResponse askQuestion(String question) {
        String schema = schemaService.getSchemaDescription();
        LlmSqlResponse generated = llmClient.generateSql(schema, question);

        // Treat LLM-generated SQL as untrusted: validate and execute on the read-only path
        QueryResultResponse result = queryExecutionService.runStudentQuery(generated.sql());

        return new AskQueryResponse(
                result.sql(),
                generated.explanation(),
                result.columns(),
                result.rows(),
                result.rowCount(),
                result.truncated()
        );
    }

    public CheckQueryResponse checkStudentQuery(String question, String studentSql) {
        String schema = schemaService.getSchemaDescription();
        CheckQueryResponse review = llmClient.checkSql(schema, question, studentSql);

        String safeSuggestedSql = "";
        if (review.suggestedSql() != null && !review.suggestedSql().isBlank()) {
            try {
                safeSuggestedSql = sqlValidator.validate(review.suggestedSql());
            } catch (InvalidSqlException ignored) {
                // Never return an unsafe SQL suggestion to the student
                safeSuggestedSql = "";
            }
        }

        return new CheckQueryResponse(review.valid(), review.feedback(), safeSuggestedSql);
    }
}
