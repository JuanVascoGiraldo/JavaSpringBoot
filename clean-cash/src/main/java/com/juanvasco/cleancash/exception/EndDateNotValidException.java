package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class EndDateNotValidException extends ApiException {
    public EndDateNotValidException() {
        super("End date cannot be before start date.", 3, HttpStatus.BAD_REQUEST);
    }
}
