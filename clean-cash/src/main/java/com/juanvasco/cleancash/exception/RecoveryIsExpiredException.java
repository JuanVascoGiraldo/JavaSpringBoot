package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class RecoveryIsExpiredException extends ApiException {
    public RecoveryIsExpiredException() {
        super("The recovery is expired", 2, HttpStatus.BAD_REQUEST);
    }
}
