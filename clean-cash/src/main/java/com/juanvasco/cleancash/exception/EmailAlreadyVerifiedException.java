package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class EmailAlreadyVerifiedException extends ApiException {
    public EmailAlreadyVerifiedException(String email) {
        super("Email " + email + " already verified", 1, HttpStatus.BAD_REQUEST);
    }
}
