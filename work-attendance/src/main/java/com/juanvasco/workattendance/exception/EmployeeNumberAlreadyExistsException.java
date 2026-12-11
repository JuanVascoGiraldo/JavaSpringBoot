package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class EmployeeNumberAlreadyExistsException extends ApiException {
    public EmployeeNumberAlreadyExistsException(String employeeNumber) {
        super("employee_number_already_exists",
                "The employee number '" + employeeNumber + "' is already registered.", HttpStatus.BAD_REQUEST);
    }
}
