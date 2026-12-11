package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class StartDateNotValidException extends ApiException {
    public StartDateNotValidException() {
        super("Start date cannot be before today.", 4, HttpStatus.BAD_REQUEST);
    }
}
