package com.querycoach.service;

import com.querycoach.dto.QueryResultResponse;
import com.querycoach.exception.InvalidSqlException;
import com.querycoach.repository.QueryRepository;
import com.querycoach.validation.SqlValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QueryExecutionServiceTest {

    @Mock
    private QueryRepository queryRepository;

    @Test
    void runsValidatedQueryAgainstRepository() {
        SqlValidator validator = new SqlValidator();
        QueryExecutionService service = new QueryExecutionService(validator, queryRepository);

        QueryResultResponse expected = new QueryResultResponse(
                "SELECT id, name FROM departments",
                List.of("id", "name"),
                List.of(List.of(1, "Engineering")),
                1,
                false
        );
        when(queryRepository.executeReadOnlyQuery("SELECT id, name FROM departments"))
                .thenReturn(expected);

        QueryResultResponse actual = service.runStudentQuery("  SELECT id, name FROM departments; ");

        assertEquals(expected, actual);
        verify(queryRepository).executeReadOnlyQuery("SELECT id, name FROM departments");
    }

    @Test
    void doesNotTouchDatabaseWhenValidationFails() {
        SqlValidator validator = new SqlValidator();
        QueryExecutionService service = new QueryExecutionService(validator, queryRepository);

        assertThrows(
                InvalidSqlException.class,
                () -> service.runStudentQuery("SELECT * FROM employees; DROP TABLE employees;")
        );
        verifyNoInteractions(queryRepository);
    }
}
