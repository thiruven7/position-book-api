package com.tradingplatform.positionbook.dto;

/**
 * The response body of POST /events
 * @param processed
 * @param message
 */
public record TradeEventsResponse(int processed, String message) {
}
