package com.querycoach.service;

import com.querycoach.dto.QueryResultResponse;
import com.querycoach.repository.QueryRepository;
import com.querycoach.validation.SqlValidator;
import org.springframework.stereotype.Service;

/**
 * Coordinates SQL validation and read-only execution.
 */
@Service
public class QueryExecutionService {

    private final SqlValidator sqlValidator;
    private final QueryRepository queryRepository;

    public QueryExecutionService(SqlValidator sqlValidator, QueryRepository queryRepository) {
        this.sqlValidator = sqlValidator;
        this.queryRepository = queryRepository;
    }

    public QueryResultResponse runStudentQuery(String rawSql) {
        String safeSql = sqlValidator.validate(rawSql);
        return queryRepository.executeReadOnlyQuery(safeSql);
    }
}
