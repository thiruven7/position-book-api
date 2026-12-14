package com.tradingplatform.positionbook.dto;

import com.tradingplatform.positionbook.model.TradeEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The request body of POST /events: a list of trade events, applied in the order given.
 */
public record TradeEventsRequest(@NotEmpty List<@NotNull @Valid TradeEvent> events) {
}
