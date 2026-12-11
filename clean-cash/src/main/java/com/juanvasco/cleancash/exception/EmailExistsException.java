package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class EmailExistsException extends ApiException {
    public EmailExistsException(String email) {
        super("Email " + email + " already exists in the db", 4, HttpStatus.BAD_REQUEST);
    }
}
