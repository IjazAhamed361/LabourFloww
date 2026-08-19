package com.example.demo.exception;

import org.springframework.http.HttpStatus;

/**
 * Base for all domain errors. Each subclass carries the HTTP status and a stable
 * machine-readable code (e.g. DUPLICATE_CLOCK_IN) so the API returns a consistent
 * error shape and clients can branch on the code instead of parsing messages.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
