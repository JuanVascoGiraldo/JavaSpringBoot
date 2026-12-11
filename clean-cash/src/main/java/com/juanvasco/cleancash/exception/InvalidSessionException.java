package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class InvalidSessionException extends ApiException {
    public InvalidSessionException() {
        super("Invalid session", 401, HttpStatus.UNAUTHORIZED);
    }
}
