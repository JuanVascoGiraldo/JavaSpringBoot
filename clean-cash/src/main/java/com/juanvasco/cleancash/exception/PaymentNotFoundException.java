package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class PaymentNotFoundException extends ApiException {
    public PaymentNotFoundException(java.util.UUID id) {
        super("Payment with ID " + id + " not found", 404, HttpStatus.NOT_FOUND);
    }
}
