package com.edupay.order_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(
            IllegalArgumentException exception
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        errorBody(
                                "BAD_REQUEST",
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException exception
    ) {

        Map<String, String> errors =
                new LinkedHashMap<>();

        exception
                .getBindingResult()
                .getFieldErrors()
                .forEach(error ->
                        errors.put(
                                error.getField(),
                                error.getDefaultMessage()
                        )
                );

        Map<String, Object> body =
                new LinkedHashMap<>();

        body.put("success", false);
        body.put("message", "Validation failed");
        body.put("errors", errors);

        return ResponseEntity
                .badRequest()
                .body(body);
    }

    @ExceptionHandler(org.springframework.web.client.RestClientResponseException.class)
    public ResponseEntity<Map<String, Object>> handleDownstream(
            org.springframework.web.client.RestClientResponseException exception
    ) {
        int s = exception.getStatusCode().value();
        if (s == 401) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorBody(
                    "TOKEN_REJECTED", "Access token rejected by downstream service (expired?)"));
        }
        if (s == 404) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorBody(
                    "NOT_FOUND", "Referenced resource not found"));
        }
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(errorBody(
                "DOWNSTREAM_ERROR", "Downstream service failed (" + s + ")"));
    }

    @ExceptionHandler(org.springframework.web.client.ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> handleUnreachable(
            org.springframework.web.client.ResourceAccessException exception
    ) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorBody(
                "DOWNSTREAM_UNAVAILABLE", "A required service is not reachable"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(
            Exception exception
    ) {

        exception.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(
                        errorBody(
                                "INTERNAL_SERVER_ERROR",
                                "An unexpected error occurred"
                        )
                );
    }

    private Map<String, Object> errorBody(
            String error,
            String message
    ) {

        Map<String, Object> body =
                new LinkedHashMap<>();

        body.put("success", false);
        body.put("error", error);
        body.put("message", message);

        return body;
    }
}