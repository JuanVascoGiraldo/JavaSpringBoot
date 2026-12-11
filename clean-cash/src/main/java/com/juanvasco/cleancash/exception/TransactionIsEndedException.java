package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class TransactionIsEndedException extends ApiException {
    public TransactionIsEndedException() {
        super("Transactions is ended.", 4, HttpStatus.BAD_REQUEST);
    }
}
