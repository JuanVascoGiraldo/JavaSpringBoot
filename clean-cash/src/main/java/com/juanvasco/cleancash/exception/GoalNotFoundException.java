package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class GoalNotFoundException extends ApiException {
    public GoalNotFoundException(java.util.UUID id) {
        super("Goal with ID " + id + " not found.", 1, HttpStatus.NOT_FOUND);
    }
}
