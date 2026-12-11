package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class StatementNotReadableException extends ApiException {
    public StatementNotReadableException() {
        super("No se pudo leer el estado de cuenta. Verifica que sea un PDF de tu banco y que no tenga contraseña.", 20, HttpStatus.BAD_REQUEST);
    }
}
