package com.tradingplatform.positionbook.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * A single trade event, as received by the API and as stored in the position history.
 * It is a record, so it is immutable: once an event is recorded it never changes.
 *
 * @param id
 * @param type
 * @param account
 * @param security
 * @param quantity
 */
public record TradeEvent(@NotNull @Positive Long id, @NotNull EventType type, @NotBlank String account,
                         @NotBlank String security, Long quantity) {
}
