package com.tradingplatform.positionbook.dto;

import com.tradingplatform.positionbook.model.TradeEvent;

import java.util.List;

/**
 * The request body of POST /events: a list of trade events, applied in the order given.
 * @param events
 */
public record TradeEventRequest(List<TradeEvent> events) {
}
