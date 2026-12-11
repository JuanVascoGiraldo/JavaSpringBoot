package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class PasswordDontMatchException extends ApiException {
    public PasswordDontMatchException() {
        super("Password don't match", 2, HttpStatus.BAD_REQUEST);
    }
}
