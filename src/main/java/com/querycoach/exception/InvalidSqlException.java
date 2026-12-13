package com.querycoach.exception;

/**
 * Thrown when a submitted SQL query violates SQL Query Coach's safety rules
 * (for example: non-SELECT statements, multiple statements, comments, or dangerous functions).
 */
public class InvalidSqlException extends RuntimeException {

    public InvalidSqlException(String message) {
        super(message);
    }
}
