package com.juanvasco.workattendance.exception;

import org.springframework.http.HttpStatus;

public class InvalidTimestampException extends ApiException {
    public InvalidTimestampException(String value) {
        super("invalid_timestamp", "Invalid TIMESTAMP header format: '" + value + "'", HttpStatus.BAD_REQUEST);
    }
}
