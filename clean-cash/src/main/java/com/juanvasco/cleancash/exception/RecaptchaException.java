package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class RecaptchaException extends ApiException {
    public RecaptchaException() {
        super("Recaptcha verification failed", 3, HttpStatus.BAD_REQUEST);
    }
}
