package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends ApiException {
    public UserNotFoundException(String id) {
        super(id == null || id.isBlank() ? "User not found" : "User with id " + id + " not found", 1, HttpStatus.NOT_FOUND);
    }
}
