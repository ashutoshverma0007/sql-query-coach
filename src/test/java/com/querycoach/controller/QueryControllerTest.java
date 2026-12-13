package com.querycoach.controller;

import com.querycoach.config.RateLimitInterceptor;
import com.querycoach.dto.AskQueryResponse;
import com.querycoach.dto.CheckQueryResponse;
import com.querycoach.dto.QueryResultResponse;
import com.querycoach.exception.GlobalExceptionHandler;
import com.querycoach.exception.InvalidSqlException;
import com.querycoach.exception.LlmServiceException;
import com.querycoach.exception.RateLimitExceededException;
import com.querycoach.service.QueryCoachService;
import com.querycoach.service.QueryExecutionService;
import com.querycoach.service.RateLimiterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(QueryController.class)
@Import({GlobalExceptionHandler.class, RateLimitInterceptor.class})
class QueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QueryExecutionService queryExecutionService;

    @MockitoBean
    private QueryCoachService queryCoachService;

    @MockitoBean
    private RateLimiterService rateLimiterService;

    @Test
    void runEndpointReturnsQueryResults() throws Exception {
        QueryResultResponse response = new QueryResultResponse(
                "SELECT id, name FROM departments",
                List.of("id", "name"),
                List.of(List.of(1, "Engineering")),
                1,
                false
        );
        when(queryExecutionService.runStudentQuery("SELECT id, name FROM departments"))
                .thenReturn(response);

        mockMvc.perform(post("/api/query/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sql": "SELECT id, name FROM departments"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sql").value("SELECT id, name FROM departments"))
                .andExpect(jsonPath("$.columns[0]").value("id"))
                .andExpect(jsonPath("$.rows[0][1]").value("Engineering"))
                .andExpect(jsonPath("$.rowCount").value(1))
                .andExpect(jsonPath("$.truncated").value(false));
    }

    @Test
    void runEndpointReturnsJsonErrorOnInvalidSql() throws Exception {
        when(queryExecutionService.runStudentQuery("DROP TABLE employees"))
                .thenThrow(new InvalidSqlException("Only a single SELECT statement is allowed."));

        mockMvc.perform(post("/api/query/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sql": "DROP TABLE employees"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Only a single SELECT statement is allowed."));
    }

    @Test
    void runEndpointReturnsJsonErrorOnBlankSql() throws Exception {
        mockMvc.perform(post("/api/query/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sql": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("SQL query must not be blank."));
    }

    @Test
    void runEndpointReturns408OnQueryTimeout() throws Exception {
        when(queryExecutionService.runStudentQuery("SELECT * FROM employees"))
                .thenThrow(new QueryTimeoutException("canceling statement due to user request"));

        mockMvc.perform(post("/api/query/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sql": "SELECT * FROM employees"}
                                """))
                .andExpect(status().isRequestTimeout())
                .andExpect(jsonPath("$.status").value(408));
    }

    @Test
    void askEndpointReturnsSqlExplanationAndRows() throws Exception {
        AskQueryResponse response = new AskQueryResponse(
                "SELECT name FROM departments",
                "1. Selects department names.",
                List.of("name"),
                List.of(List.of("Engineering")),
                1,
                false
        );
        when(queryCoachService.askQuestion("List all departments")).thenReturn(response);

        mockMvc.perform(post("/api/query/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "List all departments"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sql").value("SELECT name FROM departments"))
                .andExpect(jsonPath("$.explanation").value("1. Selects department names."))
                .andExpect(jsonPath("$.columns[0]").value("name"))
                .andExpect(jsonPath("$.rows[0][0]").value("Engineering"));
    }

    @Test
    void askEndpointReturns504OnLlmTimeout() throws Exception {
        when(queryCoachService.askQuestion("List all departments"))
                .thenThrow(new LlmServiceException(HttpStatus.GATEWAY_TIMEOUT, "LLM service timed out."));

        mockMvc.perform(post("/api/query/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "List all departments"}
                                """))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.status").value(504))
                .andExpect(jsonPath("$.message").value("LLM service timed out."));
    }

    @Test
    void askEndpointReturns400WhenLlmReturnsUnsafeSql() throws Exception {
        when(queryCoachService.askQuestion("Drop employees"))
                .thenThrow(new InvalidSqlException("Forbidden SQL keyword detected: DROP"));

        mockMvc.perform(post("/api/query/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "Drop employees"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Forbidden SQL keyword detected: DROP"));
    }

    @Test
    void checkEndpointReturnsFeedbackAndSuggestedSql() throws Exception {
        when(queryCoachService.checkStudentQuery("List employees", "SELECT * FROM employee"))
                .thenReturn(new CheckQueryResponse(
                        false,
                        "Use plural table name 'employees'.",
                        "SELECT * FROM employees"
                ));

        mockMvc.perform(post("/api/query/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "List employees", "sql": "SELECT * FROM employee"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.feedback").value("Use plural table name 'employees'."))
                .andExpect(jsonPath("$.suggestedSql").value("SELECT * FROM employees"));
    }

    @Test
    void askEndpointRejectsQuestionOver500Characters() throws Exception {
        String longQuestion = "a".repeat(501);
        mockMvc.perform(post("/api/query/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"" + longQuestion + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Question must be 500 characters or fewer."));
    }

    @Test
    void checkEndpointRejectsQuestionOver500Characters() throws Exception {
        String longQuestion = "a".repeat(501);
        mockMvc.perform(post("/api/query/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"" + longQuestion + "\", \"sql\": \"SELECT 1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Question must be 500 characters or fewer."));
    }

    @Test
    void askEndpointReturns429WhenRateLimitExceeded() throws Exception {
        doThrow(new RateLimitExceededException("Rate limit exceeded: max 10 requests per 60 seconds."))
                .when(rateLimiterService).checkAiLimit(anyString());

        mockMvc.perform(post("/api/query/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "List employees"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Rate limit exceeded: max 10 requests per 60 seconds."));
    }

    @Test
    void runEndpointReturns429WhenRateLimitExceeded() throws Exception {
        doThrow(new RateLimitExceededException("Rate limit exceeded: max 60 requests per 60 seconds."))
                .when(rateLimiterService).checkRunLimit(anyString());

        mockMvc.perform(post("/api/query/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sql": "SELECT 1"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Rate limit exceeded: max 60 requests per 60 seconds."));
    }
}
