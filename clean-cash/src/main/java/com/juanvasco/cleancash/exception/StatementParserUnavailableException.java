package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class StatementParserUnavailableException extends ApiException {
    public StatementParserUnavailableException() {
        super("La lectura de estados de cuenta no está disponible por el momento.", 22, HttpStatus.SERVICE_UNAVAILABLE);
    }
}
