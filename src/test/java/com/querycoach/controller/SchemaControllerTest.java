package com.querycoach.controller;

import com.querycoach.config.RateLimitInterceptor;
import com.querycoach.dto.SchemaResponse;
import com.querycoach.dto.SchemaResponse.ColumnSchema;
import com.querycoach.dto.SchemaResponse.ForeignKeySchema;
import com.querycoach.dto.SchemaResponse.TableSchema;
import com.querycoach.exception.GlobalExceptionHandler;
import com.querycoach.service.SchemaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SchemaController.class)
@Import(GlobalExceptionHandler.class)
class SchemaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SchemaService schemaService;

    @MockitoBean
    private RateLimitInterceptor rateLimitInterceptor;

    @Test
    void schemaEndpointReturnsTablesAndForeignKeys() throws Exception {
        SchemaResponse schema = new SchemaResponse(
                List.of(new TableSchema(
                        "departments",
                        List.of(new ColumnSchema("id", "integer", false),
                                new ColumnSchema("name", "character varying", false))
                )),
                List.of(new ForeignKeySchema("employees", "department_id", "departments", "id"))
        );
        when(schemaService.getSchema()).thenReturn(schema);

        mockMvc.perform(get("/api/schema"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tables[0].name").value("departments"))
                .andExpect(jsonPath("$.tables[0].columns[1].name").value("name"))
                .andExpect(jsonPath("$.foreignKeys[0].sourceTable").value("employees"))
                .andExpect(jsonPath("$.foreignKeys[0].targetTable").value("departments"));
    }
}
