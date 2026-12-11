package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class GoalIsEndedException extends ApiException {
    public GoalIsEndedException() {
        super("The goal is already ended", 1, HttpStatus.BAD_REQUEST);
    }
}
