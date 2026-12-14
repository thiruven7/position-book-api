package com.tradingplatform.positionbook.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * The response body for the exceptions
 * @param timestamp
 * @param status
 * @param message
 * @param errors
 * @param failedEventId
 * @param failedEventIndex
 * @param processed
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String message,
        Map<String, String> errors,
        Long failedEventId,
        Integer failedEventIndex,
        Integer processed) {

    public static ErrorResponse of(HttpStatus status, String message) {
        return new ErrorResponse(LocalDateTime.now(), status.value(), message, null, null, null, null);
    }

    public static ErrorResponse withErrors(HttpStatus status, String message, Map<String, String> errors) {
        return new ErrorResponse(LocalDateTime.now(), status.value(), message, errors, null, null, null);
    }
}
