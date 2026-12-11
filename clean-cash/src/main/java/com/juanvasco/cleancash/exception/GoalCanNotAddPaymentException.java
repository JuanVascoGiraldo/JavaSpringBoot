package com.juanvasco.cleancash.exception;

import org.springframework.http.HttpStatus;

public class GoalCanNotAddPaymentException extends ApiException {
    public GoalCanNotAddPaymentException() {
        super("Goal can not add payment, goal is ended or does not initialize", 1, HttpStatus.BAD_REQUEST);
    }
}
