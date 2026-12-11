package com.juanvasco.workattendance.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Centralized error handling, with the same format as the FastAPI ErrorMiddleWare:
 * {"name": "...", "message": "..."} plus an "errors" list for validation failures.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> apiError(ApiException ex) {
        log.warn("Business error {}: {}", ex.getName(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(body(ex.getName(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalidBody(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "field", toSnakeCase(error.getField()),
                        "message", String.valueOf(error.getDefaultMessage()),
                        "type", String.valueOf(error.getCode())))
                .toList();
        Map<String, Object> body = body("validation_error", "Validation failed");
        body.put("errors", errors);
        return ResponseEntity.unprocessableEntity().body(body);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, ConstraintViolationException.class})
    ResponseEntity<Map<String, Object>> unreadable(Exception ex) {
        return ResponseEntity.unprocessableEntity().body(body("validation_error", "Malformed or invalid request body"));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<Map<String, Object>> badParameter(Exception ex) {
        return ResponseEntity.unprocessableEntity().body(body("validation_error", ex.getMessage()));
    }

    /** Race between two requests (for example, two simultaneous check-ins): the database detects it. */
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ResponseEntity<Map<String, Object>> conflict(Exception ex) {
        log.warn("Concurrent modification or constraint violation: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(body("conflict", "The resource was modified by another request. Please retry."));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            // Standard Spring HTTP errors (404, 405, 415...): keep their status code.
            return ResponseEntity.status(errorResponse.getStatusCode())
                    .body(body("http_error", errorResponse.getBody().getDetail()));
        }
        log.error("Unexpected error", ex);
        return ResponseEntity.internalServerError().body(Map.of("status", "An error has occurred"));
    }

    private static Map<String, Object> body(String name, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("message", message);
        return body;
    }

    static String toSnakeCase(String field) {
        return field.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }
}
