package com.tradingplatform.positionbook.exception;

import org.springframework.http.HttpStatus;

/**
 * Custom Exception class to handle the Exception while processing the batch events
 */
public class BatchProcessingException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int eventIndex;
    private final long eventId;
    private final HttpStatus status;

    public BatchProcessingException(int eventIndex, long eventId, PositionBookException cause) {
        super(cause.getMessage(), cause);
        this.eventIndex = eventIndex;
        this.eventId = eventId;
        this.status = cause.getStatus();
    }

    /**
     * Position of the failing event in the request, starting at 0.
     */
    public int getEventIndex() {
        return eventIndex;
    }

    public long getEventId() {
        return eventId;
    }

    /**
     * Number of events applied before the failure.
     */
    public int getProcessed() {
        return eventIndex;
    }

    public HttpStatus getStatus() {
        return status;
    }

}
