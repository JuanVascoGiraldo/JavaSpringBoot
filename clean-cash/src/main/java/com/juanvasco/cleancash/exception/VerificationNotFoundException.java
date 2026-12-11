package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class VerificationNotFoundException extends ApiException {
    public VerificationNotFoundException(String id) {
        super("Verification with id: " + id + " was  not found", 1, HttpStatus.UNAUTHORIZED);
    }
}
