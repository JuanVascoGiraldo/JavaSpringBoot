package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class CheckOutBeforeCheckInException extends ApiException {
    public CheckOutBeforeCheckInException() {
        super("check_out_before_check_in", "Cannot check out with a time earlier than check in.", HttpStatus.BAD_REQUEST);
    }
}
