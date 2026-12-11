package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class ImportLimitExceededException extends ApiException {
    public ImportLimitExceededException() {
        super("Se pueden importar como máximo 300 movimientos a la vez.", 23, HttpStatus.BAD_REQUEST);
    }
}
