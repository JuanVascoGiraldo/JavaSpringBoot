package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class UsernameAlreadyExistsException extends ApiException {
    public UsernameAlreadyExistsException(String username) {
        super("Username " + username + " already exists in the db", 5, HttpStatus.BAD_REQUEST);
    }
}
