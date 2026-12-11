package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class AttributeIsNotValidException extends ApiException {
    public AttributeIsNotValidException(String attribute) {
        super("Attribute " + attribute + " is not valid", 0, HttpStatus.BAD_REQUEST);
    }
}
