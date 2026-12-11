package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class PasswordIsNotValidException extends ApiException {
    public PasswordIsNotValidException() {
        super("The password must contain at least 8 characters, one lowercase letter, one uppercase letter, and one number.", 1, HttpStatus.BAD_REQUEST);
    }
}
