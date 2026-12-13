package com.tradingplatform.positionbook.exception;

import org.springframework.http.HttpStatus;

/**
 * Custom exception for Position Book API errors.
 */

public class PositionBookException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final HttpStatus status;

    public PositionBookException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
