package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class PeriodicGoalNotValidException extends ApiException {
    public PeriodicGoalNotValidException() {
        super("A periodic goal must have a valid period and amount per period", 2, HttpStatus.BAD_REQUEST);
    }
}
