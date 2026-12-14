package com.tradingplatform.positionbook.dto;

/**
 * The response body of POST /events
 */
public record TradeEventsResponse(int processed, String message) {
}
