package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class NonUniqueNotValidException extends ApiException {
    public NonUniqueNotValidException() {
        super("Non unique transactions are not valid", 2, HttpStatus.BAD_REQUEST);
    }
}
