package com.querycoach.controller;

import com.querycoach.dto.AskQueryRequest;
import com.querycoach.dto.AskQueryResponse;
import com.querycoach.dto.CheckQueryRequest;
import com.querycoach.dto.CheckQueryResponse;
import com.querycoach.dto.QueryResultResponse;
import com.querycoach.dto.RunQueryRequest;
import com.querycoach.service.QueryCoachService;
import com.querycoach.service.QueryExecutionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API endpoints for asking natural-language SQL questions, running student SQL,
 * and checking student SQL for mistakes.
 */
@RestController
@RequestMapping("/api/query")
public class QueryController {

    private final QueryExecutionService queryExecutionService;
    private final QueryCoachService queryCoachService;

    public QueryController(
            QueryExecutionService queryExecutionService,
            QueryCoachService queryCoachService) {
        this.queryExecutionService = queryExecutionService;
        this.queryCoachService = queryCoachService;
    }

    @PostMapping("/ask")
    public ResponseEntity<AskQueryResponse> askQuestion(@Valid @RequestBody AskQueryRequest request) {
        AskQueryResponse response = queryCoachService.askQuestion(request.question());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/run")
    public ResponseEntity<QueryResultResponse> runQuery(@Valid @RequestBody RunQueryRequest request) {
        QueryResultResponse result = queryExecutionService.runStudentQuery(request.sql());
        return ResponseEntity.ok(result);
    }

    @PostMapping("/check")
    public ResponseEntity<CheckQueryResponse> checkQuery(@Valid @RequestBody CheckQueryRequest request) {
        CheckQueryResponse response = queryCoachService.checkStudentQuery(request.question(), request.sql());
        return ResponseEntity.ok(response);
    }
}
