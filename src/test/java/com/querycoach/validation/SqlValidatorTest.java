package com.querycoach.validation;

import com.querycoach.exception.InvalidSqlException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlValidatorTest {

    private SqlValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SqlValidator();
    }

    @Test
    @DisplayName("Allows a simple SELECT query and trims whitespace")
    void allowsSimpleSelect() {
        String result = validator.validate("  SELECT id, first_name FROM employees  ");
        assertEquals("SELECT id, first_name FROM employees", result);
    }

    @Test
    @DisplayName("Allows a single optional trailing semicolon and strips it")
    void allowsSingleTrailingSemicolon() {
        String result = validator.validate("SELECT name, budget FROM departments;");
        assertEquals("SELECT name, budget FROM departments", result);
    }

    @Test
    @DisplayName("Allows JOIN, GROUP BY, aggregates, and lowercase select")
    void allowsComplexReadOnlyQuery() {
        String sql = """
                select d.name, count(e.id) as employee_count
                from departments d
                left join employees e on e.department_id = d.id
                group by d.name
                order by employee_count desc
                limit 10;
                """;
        String expected = """
                select d.name, count(e.id) as employee_count
                from departments d
                left join employees e on e.department_id = d.id
                group by d.name
                order by employee_count desc
                limit 10""";
        assertEquals(expected, validator.validate(sql));
    }

    @Test
    @DisplayName("Allows keywords inside single-quoted string literals without false positives")
    void allowsForbiddenWordsInsideStringLiterals() {
        String sql = "SELECT * FROM employees WHERE job_title = 'Drop Delete Into' AND last_name = 'O''Connor'";
        assertEquals(sql, validator.validate(sql));
    }

    @Test
    @DisplayName("Rejects null, blank, and semicolon-only input")
    void rejectsNullOrBlank() {
        assertThrows(InvalidSqlException.class, () -> validator.validate(null));
        assertThrows(InvalidSqlException.class, () -> validator.validate("   "));
        assertThrows(InvalidSqlException.class, () -> validator.validate(" ; "));
    }

    @ParameterizedTest
    @DisplayName("Rejects multiple statements separated by semicolons")
    @ValueSource(strings = {
            "SELECT * FROM employees; DROP TABLE employees;",
            "SELECT * FROM employees; SELECT * FROM salaries",
            "SELECT 1;;"
    })
    void rejectsMultipleStatements(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @DisplayName("Rejects SQL comments hiding keywords or breaking tokens")
    @ValueSource(strings = {
            "SELECT * FROM employees -- DROP TABLE employees",
            "SELECT /* comment */ * FROM employees",
            "SELECT * FROM employees /* ; DELETE FROM employees */",
            "SEL/*bypass*/ECT * FROM employees",
            "-- harmless comment\nSELECT * FROM employees"
    })
    void rejectsComments(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @DisplayName("Rejects lowercase and mixed-case DROP, DELETE, INSERT, UPDATE, ALTER")
    @ValueSource(strings = {
            "drop table employees",
            "dRoP TaBlE departments;",
            "delete from salaries where id = 1",
            "DeLeTe FROM employees",
            "insert into departments (name, location, budget) values ('Ops', 'NYC', 1000)",
            "uPdAtE employees SET is_active = false",
            "aLtEr TABLE employees ADD COLUMN age INT",
            "truncate table salaries",
            "create table hack (id int)"
    })
    void rejectsMutatingAndDdlStatements(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @DisplayName("Rejects SELECT ... INTO which creates tables in PostgreSQL")
    @ValueSource(strings = {
            "SELECT * INTO backup_employees FROM employees",
            "select first_name, last_name into temp_names from employees;",
            "SELECT id InTo new_tbl FROM departments"
    })
    void rejectsSelectInto(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @DisplayName("Rejects dangerous PostgreSQL functions like pg_sleep and pg_read_file")
    @ValueSource(strings = {
            "SELECT pg_sleep(5)",
            "SELECT PG_SLEEP(10);",
            "SELECT pg_sleep_for('5 seconds')",
            "SELECT pg_read_file('/etc/passwd')",
            "SELECT pg_catalog.pg_read_file('pg_hba.conf')",
            "SELECT pg_read_binary_file('/etc/shadow')",
            "SELECT pg_ls_dir('.')",
            "SELECT pg_terminate_backend(1234)",
            "SELECT dblink_connect('host=127.0.0.1 dbname=postgres')",
            "SELECT lo_export(12345, '/tmp/dump.txt')",
            "SELECT set_config('log_statement', 'all', false)"
    })
    void rejectsDangerousFunctions(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }

    @ParameterizedTest
    @DisplayName("Rejects unclosed quotes and dollar-quoted strings")
    @ValueSource(strings = {
            "SELECT * FROM employees WHERE first_name = 'Aarav",
            "SELECT $$DROP TABLE employees$$",
            "SELECT $tag$hello$tag$"
    })
    void rejectsQuotingBypassAttempts(String sql) {
        assertThrows(InvalidSqlException.class, () -> validator.validate(sql));
    }
}
