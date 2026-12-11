package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class NeedToSendAgainException extends ApiException {
    public NeedToSendAgainException() {
        super("it is necessary to send the verification again", 3, HttpStatus.BAD_REQUEST);
    }
}
