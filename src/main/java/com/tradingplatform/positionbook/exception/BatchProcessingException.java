package com.tradingplatform.positionbook.exception;

import org.springframework.http.HttpStatus;

public class BatchProcessingException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int eventIndex;
    private final long eventId;

    public BatchProcessingException(int eventIndex, long eventId, RuntimeException cause) {
        super(cause.getMessage(), cause);
        this.eventIndex = eventIndex;
        this.eventId = eventId;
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

    /**
     * The status of the underlying rule that failed, or 500 if the failure was unexpected.
     */
    public HttpStatus getStatus() {
        if (getCause() instanceof PositionBookException positionBookException) {
            return positionBookException.getStatus();
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
