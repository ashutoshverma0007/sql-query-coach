package com.querycoach.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querycoach.config.LlmProperties;
import com.querycoach.dto.LlmSqlResponse;
import com.querycoach.exception.LlmServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenAiCompatibleLlmClientTest {

    private static final String SECRET_API_KEY = "sk-test-secret-do-not-leak";

    private MockRestServiceServer mockServer;
    private LlmProperties properties;
    private OpenAiCompatibleLlmClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();

        properties = new LlmProperties();
        properties.setBaseUrl("https://api.example.com/v1");
        properties.setModel("gpt-test");
        properties.setApiKey(SECRET_API_KEY);

        client = new OpenAiCompatibleLlmClient(builder.build(), properties, new ObjectMapper());
    }

    @Test
    void parsesCleanJsonResponseFromChatCompletions() {
        String apiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"sql\\": \\"SELECT id, name FROM departments\\", \\"explanation\\": \\"1. Reads id and name.\\"}"
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(requestTo("https://api.example.com/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SECRET_API_KEY))
                .andExpect(content().string(containsString("departments")))
                .andExpect(content().string(containsString("List departments")))
                .andRespond(withSuccess(apiResponse, MediaType.APPLICATION_JSON));

        LlmSqlResponse result = client.generateSql("table departments(id, name)", "List departments");

        assertEquals("SELECT id, name FROM departments", result.sql());
        assertEquals("1. Reads id and name.", result.explanation());
        mockServer.verify();
    }

    @Test
    void parsesMarkdownFencedJsonDefensively() {
        String fencedContent = """
                Here is the result:
                ```json
                {
                  "sql": "SELECT COUNT(*) FROM employees",
                  "explanation": "1. Counts all employee rows."
                }
                ```
                """;
        String apiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": %s
                      }
                    }
                  ]
                }
                """.formatted(toJsonString(fencedContent));

        mockServer.expect(requestTo("https://api.example.com/v1/chat/completions"))
                .andRespond(withSuccess(apiResponse, MediaType.APPLICATION_JSON));

        LlmSqlResponse result = client.generateSql("table employees(id)", "How many employees?");

        assertEquals("SELECT COUNT(*) FROM employees", result.sql());
        assertEquals("1. Counts all employee rows.", result.explanation());
        mockServer.verify();
    }

    @Test
    void rejectsMalformedLlmJsonWithClearError() {
        String apiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "Sorry, I cannot help with that."
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(requestTo("https://api.example.com/v1/chat/completions"))
                .andRespond(withSuccess(apiResponse, MediaType.APPLICATION_JSON));

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> client.generateSql("schema", "question")
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
    }

    @Test
    void mapsUnauthorizedErrorWithoutLeakingApiKey() {
        mockServer.expect(requestTo("https://api.example.com/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> client.generateSql("schema", "question")
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertFalse(ex.getMessage().contains(SECRET_API_KEY));
        assertFalse(properties.toString().contains(SECRET_API_KEY));
    }

    @Test
    void mapsSocketTimeoutToGatewayTimeout() {
        mockServer.expect(requestTo("https://api.example.com/v1/chat/completions"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> client.generateSql("schema", "question")
        );
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatus());
    }

    @Test
    void failsFastWhenApiKeyIsMissing() {
        properties.setApiKey(" ");

        LlmServiceException ex = assertThrows(
                LlmServiceException.class,
                () -> client.generateSql("schema", "question")
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    private String toJsonString(String raw) {
        try {
            return new ObjectMapper().writeValueAsString(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
