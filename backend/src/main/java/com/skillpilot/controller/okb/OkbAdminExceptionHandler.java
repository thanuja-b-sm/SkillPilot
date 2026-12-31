package com.skillpilot.controller.okb;

import com.skillpilot.exception.ErrorResponse;
import com.skillpilot.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;

/**
 * Scoped exception translator for Stage F OKB Admin REST APIs.
 * Keeps GlobalExceptionHandler unchanged for legacy and student endpoints.
 */
@RestControllerAdvice(basePackages = "com.skillpilot.controller.okb")
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class OkbAdminExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        String msg = ex.getMessage() != null ? ex.getMessage() : "Invalid request argument.";
        log.warn("OKB bad request at [{}]: {}", request.getRequestURI(), msg);
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", msg, request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(IllegalStateException ex, HttpServletRequest request) {
        String msg = ex.getMessage() != null ? ex.getMessage() : "Operation conflicts with current resource state.";
        log.warn("OKB state conflict at [{}]: {}", request.getRequestURI(), msg);
        return build(HttpStatus.CONFLICT, "STATE_CONFLICT", msg, request);
    }

    @ExceptionHandler({
            DataIntegrityViolationException.class,
            PessimisticLockingFailureException.class,
            OptimisticLockingFailureException.class
    })
    public ResponseEntity<ErrorResponse> handleDbConflict(Exception ex, HttpServletRequest request) {
        log.warn("OKB database/concurrency conflict at [{}]: {}", request.getRequestURI(), ex.getClass().getSimpleName());
        return build(
                HttpStatus.CONFLICT,
                "CONCURRENCY_OR_CONSTRAINT_CONFLICT",
                "Operation could not be completed due to a concurrent update or database constraint.",
                request
        );
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message, HttpServletRequest request) {
        ErrorResponse body = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .code(code)
                .error(status.getReasonPhrase())
                .message(message)
                .path(request.getRequestURI())
                .build();
        return ResponseEntity.status(status).body(body);
    }
}
