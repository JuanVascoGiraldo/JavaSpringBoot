package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class RecaptchaServiceException extends ApiException {
    public RecaptchaServiceException() {
        super("An error occurred while verifying the reCAPTCHA token", 1, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
