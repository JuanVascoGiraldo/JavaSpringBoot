package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class SupervisorNotFoundException extends ApiException {
    public SupervisorNotFoundException(UUID supervisorId) {
        super("supervisor_not_found",
                "Supervisor with id '" + supervisorId + "' was not found or is not a supervisor.", HttpStatus.BAD_REQUEST);
    }
}
