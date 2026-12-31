package com.edupay.payment_service.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> concurrentUpdate(OptimisticLockingFailureException e) {
        return body(HttpStatus.CONFLICT, "CONFLICT", "The payment was updated by another request; retry");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException e) {
        return body(HttpStatus.BAD_REQUEST, "BAD_REQUEST", e.getMessage());
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<Map<String, Object>> badSignature(SecurityException e) {
        return body(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> accessDenied(AccessDeniedException e) {
        return body(HttpStatus.FORBIDDEN, "FORBIDDEN", e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> conflict(IllegalStateException e) {
        return body(HttpStatus.CONFLICT, "CONFLICT", e.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Map<String, Object>> missingHeader(MissingRequestHeaderException e) {
        return body(HttpStatus.BAD_REQUEST, "MISSING_HEADER",
                "Required header is missing: " + e.getHeaderName());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(f -> errors.put(f.getField(), f.getDefaultMessage()));
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("success", false);
        b.put("error", "VALIDATION_ERROR");
        b.put("errors", errors);
        b.put("timestamp", Instant.now().toString());
        return ResponseEntity.badRequest().body(b);
    }

    /** Downstream (user-service / order-service) answered with 4xx/5xx. */
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Map<String, Object>> downstream(RestClientResponseException e) {
        int s = e.getStatusCode().value();
        log.warn("Downstream call failed: {} {}", s, e.getMessage());
        if (s == 401) {
            return body(HttpStatus.UNAUTHORIZED, "TOKEN_REJECTED",
                    "Access token was rejected by a downstream service (expired or wrong issuer). Get a fresh token.");
        }
        if (s == 403) {
            return body(HttpStatus.FORBIDDEN, "FORBIDDEN", "Downstream service denied access");
        }
        if (s == 404) {
            return body(HttpStatus.NOT_FOUND, "NOT_FOUND", "Referenced resource was not found");
        }
        if (s == 400) {
            return body(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Downstream service rejected the request");
        }
        return body(HttpStatus.BAD_GATEWAY, "DOWNSTREAM_ERROR", "Downstream service failed (" + s + ")");
    }

    /** Downstream not reachable (service down / connection refused / timeout). */
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> unreachable(ResourceAccessException e) {
        log.error("Downstream unreachable", e);
        return body(HttpStatus.SERVICE_UNAVAILABLE, "DOWNSTREAM_UNAVAILABLE",
                "A required service (user-service or order-service) is not reachable");
    }

    /** e.g. uk_payment_order / uk_payment_idempotency hit by a concurrent request. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> integrity(DataIntegrityViolationException e) {
        log.warn("Data integrity violation", e);
        return body(HttpStatus.CONFLICT, "CONFLICT",
                "A payment for this order / idempotency key already exists");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> generic(Exception e) {
        log.error("Unhandled exception", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "An unexpected error occurred");
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String error, String message) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("success", false);
        b.put("error", error);
        b.put("message", message);
        b.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).body(b);
    }
}
