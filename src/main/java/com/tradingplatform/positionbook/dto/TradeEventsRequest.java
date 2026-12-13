package com.tradingplatform.positionbook.dto;

import com.tradingplatform.positionbook.model.TradeEvent;

import java.util.List;

/**
 * The request body of POST /events: a list of trade events, applied in the order given.
 * @param events
 */
public record TradeEventsRequest(List<TradeEvent> events) {
}
