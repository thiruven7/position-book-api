package com.tradingplatform.positionbook.model;

/**
 * A single trade event, as received by the API and as stored in the position history.
 * It is a record, so it is immutable: once an event is recorded it never changes.
 * @param id
 * @param type
 * @param account
 * @param security
 * @param quantity
 */
public record TradeEvent(Long id, EventType type, String account, String security, Long quantity) {
}
