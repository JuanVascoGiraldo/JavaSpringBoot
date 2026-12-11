package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class TransactionNotFoundException extends ApiException {
    public TransactionNotFoundException(java.util.UUID id) {
        super("Transaction with ID " + id + " not found.", 1, HttpStatus.NOT_FOUND);
    }
}
