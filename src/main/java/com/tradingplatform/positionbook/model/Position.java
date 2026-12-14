package com.tradingplatform.positionbook.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The current holding of one security in one trading account, together with the
 * events that make it up. This is also what the GET endpoint returns.
 * <p>
 * It is immutable. Changing a position creates a new Position, so a reader can never
 * see a half-updated one.
 */
public record Position(String account, String security, long quantity, List<TradeEvent> events) {

    /**
     * A position that has no events yet.
     */
    public static Position empty(String account, String security) {
        return new Position(account, security, 0L, List.of());
    }

    /**
     * Returns a new position with the quantity changed and the event added to the history.
     */
    public Position withChange(long quantityChange, TradeEvent event) {
        List<TradeEvent> updatedEvents = new ArrayList<>(events);
        updatedEvents.add(event);
        return new Position(account, security, quantity + quantityChange, List.copyOf(updatedEvents));
    }
}
