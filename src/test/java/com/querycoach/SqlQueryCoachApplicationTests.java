package com.querycoach;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Basic Stage 1 sanity test.
 * Full database integration tests are separate from fast unit tests
 * so the test suite can run without requiring a live PostgreSQL instance.
 */
class SqlQueryCoachApplicationTests {

    @Test
    void applicationClassLoads() {
        SqlQueryCoachApplication app = new SqlQueryCoachApplication();
        assertNotNull(app);
    }
}
