package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class ConceptIsNotValidException extends ApiException {
    public ConceptIsNotValidException(String type) {
        super("Concept for " + type + " is not valid", 2, HttpStatus.BAD_REQUEST);
    }
}
