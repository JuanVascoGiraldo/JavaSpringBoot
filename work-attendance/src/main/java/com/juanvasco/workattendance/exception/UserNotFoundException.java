package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends ApiException {
    public UserNotFoundException(String identifier) {
        super("user_not_found", "User with id '" + identifier + "' was not found.", HttpStatus.NOT_FOUND);
    }
}
