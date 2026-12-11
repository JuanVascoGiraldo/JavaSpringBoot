package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class StatementTooLargeException extends ApiException {
    public StatementTooLargeException() {
        super("El estado de cuenta es demasiado grande. El límite es de 3 MB.", 21, HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
