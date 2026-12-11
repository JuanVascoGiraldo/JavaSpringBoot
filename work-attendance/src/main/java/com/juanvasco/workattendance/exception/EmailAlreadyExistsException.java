package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class EmailAlreadyExistsException extends ApiException {
    public EmailAlreadyExistsException(String email) {
        super("email_already_exists", "The email '" + email + "' is already registered.", HttpStatus.BAD_REQUEST);
    }
}
