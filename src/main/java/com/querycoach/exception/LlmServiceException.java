package com.querycoach.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when calling or parsing the external LLM API fails (timeout, auth, malformed JSON, etc.).
 */
public class LlmServiceException extends RuntimeException {

    private final HttpStatus status;

    public LlmServiceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public LlmServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
