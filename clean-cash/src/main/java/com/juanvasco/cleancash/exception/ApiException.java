package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

/**
 * Business error. Keeps the same error_code, message and HTTP status as the FastAPI version,
 * so the frontend keeps working: the response body is {"error_code": ..., "message": ...}.
 */
public abstract class ApiException extends RuntimeException {

    private final int errorCode;
    private final HttpStatus status;

    protected ApiException(String message, int errorCode, HttpStatus status) {
        super(message);
        this.errorCode = errorCode;
        this.status = status;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
