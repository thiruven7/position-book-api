package com.tradingplatform.positionbook.dto;

import com.tradingplatform.positionbook.model.TradeEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * The request body of POST /events: a list of trade events, applied in the order given.
 *
 * @param events
 */
public record TradeEventsRequest(@NotEmpty List<@Valid TradeEvent> events) {
}
