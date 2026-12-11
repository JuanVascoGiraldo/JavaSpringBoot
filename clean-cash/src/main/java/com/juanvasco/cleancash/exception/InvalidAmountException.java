package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class InvalidAmountException extends ApiException {
    public InvalidAmountException() {
        super("Amount not valid, The amount is not valid. It must be greater than 0.", 5, HttpStatus.BAD_REQUEST);
    }
}
