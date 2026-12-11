package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class CheckOutWithoutCheckInException extends ApiException {
    public CheckOutWithoutCheckInException() {
        super("check_out_without_check_in", "Cannot check out because check in was not registered.", HttpStatus.BAD_REQUEST);
    }
}
