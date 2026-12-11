package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

/**
 * Business error with a stable name (snake_case) and its HTTP status.
 * GlobalExceptionHandler turns it into {"name": ..., "message": ...}.
 */
public abstract class ApiException extends RuntimeException {

    private final String name;
    private final HttpStatus status;

    protected ApiException(String name, String message, HttpStatus status) {
        super(message);
        this.name = name;
        this.status = status;
    }

    public String getName() {
        return name;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
