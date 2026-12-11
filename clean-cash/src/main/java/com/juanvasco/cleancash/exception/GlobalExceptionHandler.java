package com.juanvasco.cleancash.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;

/**
 * Same response formats as the FastAPI version:
 * <ul>
 *   <li>business errors: {"error_code": 4, "message": "..."} with their HTTP status;</li>
 *   <li>invalid input: 422 {"detail": [{"loc": ["body", "field"], "msg": "...", "type": "..."}]};</li>
 *   <li>unexpected errors: 500 {"status": "An error has occurred"}.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> business(ApiException ex) {
        log.warn("Business error {}: {}", ex.getClass().getSimpleName(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error_code", ex.getErrorCode(), "message", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalidBody(MethodArgumentNotValidException ex) {
        List<Map<String, Object>> detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.<String, Object>of(
                        "loc", List.of("body", toSnakeCase(error.getField())),
                        "msg", String.valueOf(error.getDefaultMessage()),
                        "type", String.valueOf(error.getCode())))
                .toList();
        return ResponseEntity.unprocessableEntity().body(Map.of("detail", detail));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.unprocessableEntity().body(Map.of("detail", List.of(Map.of(
                "loc", List.of("body"), "msg", "Invalid or malformed request body", "type", "value_error"))));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, Object>> badPathValue(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.unprocessableEntity().body(Map.of("detail", List.of(Map.of(
                "loc", List.of("path", ex.getName()), "msg", "Invalid value", "type", "value_error"))));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("detail", "Not Found"));
    }

    /** Two requests changed the same row at once, or a unique value already exists. */
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ResponseEntity<Map<String, Object>> conflict(Exception ex) {
        log.warn("Concurrent modification or constraint violation: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "error_code", 409, "message", "The resource was modified by another request. Please retry."));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            // Standard Spring HTTP errors (405, 415...): keep their status code.
            return ResponseEntity.status(errorResponse.getStatusCode())
                    .body(Map.of("detail", String.valueOf(errorResponse.getBody().getDetail())));
        }
        log.error("Unexpected error", ex);
        return ResponseEntity.internalServerError().body(Map.of("status", "An error has occurred"));
    }

    static String toSnakeCase(String field) {
        return field.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }
}
