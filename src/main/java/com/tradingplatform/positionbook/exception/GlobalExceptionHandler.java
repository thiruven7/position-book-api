package com.tradingplatform.positionbook.exception;

import com.tradingplatform.positionbook.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler class for the position-book-api service
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * A business rule was broken, for example duplicate id, unknown cancel or bad quantity.
     */
    @ExceptionHandler(PositionBookException.class)
    public ResponseEntity<ErrorResponse> handlePositionBookException(PositionBookException ex) {
        log.warn("Request rejected: {}", ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(ErrorResponse.of(ex.getStatus(), ex.getMessage()));
    }

    /**
     * One event in the request failed. Events before it stay applied.
     */
    @ExceptionHandler(BatchProcessingException.class)
    public ResponseEntity<ErrorResponse> handleBatchProcessingException(BatchProcessingException ex) {
        log.warn("Event {} at index {} rejected after {} event(s) applied: {}",
                ex.getEventId(), ex.getEventIndex(), ex.getProcessed(), ex.getMessage());
        HttpStatus status = ex.getStatus();
        ErrorResponse body = new ErrorResponse(LocalDateTime.now(), status.value(), ex.getMessage(),
                null, ex.getEventId(), ex.getEventIndex(), ex.getProcessed());
        return ResponseEntity.status(status).body(body);
    }

    /**
     * Field validation on the request body, for example a blank account.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleRequestBodyValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.merge(error.getField(), error.getDefaultMessage(), (a, b) -> a + "; " + b));
        log.warn("Request validation failed: {}", errors);
        return ResponseEntity.badRequest()
                .body(ErrorResponse.withErrors(HttpStatus.BAD_REQUEST, "Validation failed", errors));
    }

    /**
     * Validation on path variables, for example a blank account in the URL.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handlePathValidation(HandlerMethodValidationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                errors.put(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        log.warn("Parameter validation failed: {}", errors);
        return ResponseEntity.badRequest()
                .body(ErrorResponse.withErrors(HttpStatus.BAD_REQUEST, "Validation failed", errors));
    }

    /**
     * Malformed JSON, a missing body, or a type that is not BUY, SELL or CANCEL.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        log.warn("Request body could not be read: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(ErrorResponse.of(HttpStatus.BAD_REQUEST,
                "Request body is missing or malformed. Check the JSON and that type is BUY, SELL or CANCEL"));
    }

    /**
     * Handles unexpected exceptions and Spring framework errors
     * that are not handled by more specific exception handlers.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse springError) {
            HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
            log.warn("Request failed with {}: {}", status, ex.getMessage());
            return ResponseEntity.status(status).body(ErrorResponse.of(status, status.getReasonPhrase()));
        }
        log.error("Unexpected error", ex);
        return ResponseEntity.internalServerError()
                .body(ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred"));
    }
}
