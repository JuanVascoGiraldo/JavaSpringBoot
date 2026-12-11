package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class InvalidEmployeeNumberException extends ApiException {
    public InvalidEmployeeNumberException() {
        super("invalid_employee_number", "Invalid employee number for this email.", HttpStatus.UNAUTHORIZED);
    }
}
