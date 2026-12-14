package com.tradingplatform.positionbook.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class to test the Position record.
 */
class PositionTest {

    private static TradeEvent buy(long id, long quantity) {
        return new TradeEvent(id, EventType.BUY, "ACC1", "SEC1", quantity);
    }

    /**
     * Verifies an empty position has no quantity and no events
     */
    @Test
    @DisplayName("An empty position has no quantity and no events")
    void testEmptyPosition() {

        // when
        Position position = Position.empty("ACC1", "SEC1");

        // then
        assertEquals("ACC1", position.account());
        assertEquals("SEC1", position.security());
        assertEquals(0, position.quantity());
        assertTrue(position.events().isEmpty());
    }

    /**
     * Verifies withChange adds to the quantity and appends the event
     */
    @Test
    @DisplayName("withChange adds to the quantity and appends the event")
    void testWithChangeAddsQuantityAndEvent() {

        // given
        TradeEvent event = buy(1, 100);

        // when
        Position updated = Position.empty("ACC1", "SEC1").withChange(100, event);

        // then
        assertEquals(100, updated.quantity());
        assertEquals(List.of(event), updated.events());
    }

    /**
     * Verifies withChange accepts a negative change
     */
    @Test
    @DisplayName("withChange accepts a negative change")
    void testWithChangeAcceptsNegativeChange() {

        // given
        TradeEvent sell = new TradeEvent(2L, EventType.SELL, "ACC1", "SEC1", 30L);

        // when
        Position updated = Position.empty("ACC1", "SEC1").withChange(100, buy(1, 100)).withChange(-30, sell);

        // then
        assertEquals(70, updated.quantity());
        assertEquals(2, updated.events().size());
    }

    /**
     * Verifies withChange leaves the original position unchanged
     */
    @Test
    @DisplayName("withChange leaves the original position unchanged")
    void testOriginalPositionIsNotChanged() {

        // given
        Position original = Position.empty("ACC1", "SEC1").withChange(100, buy(1, 100));

        // when
        original.withChange(5, buy(2, 5));

        // then
        assertEquals(100, original.quantity());
        assertEquals(1, original.events().size());
    }

    /**
     * Verifies the events list cannot be modified from outside
     */
    @Test
    @DisplayName("The events list cannot be modified from outside")
    void testEventsListCannotBeModified() {

        // given
        Position position = Position.empty("ACC1", "SEC1").withChange(100, buy(1, 100));

        // then
        assertThrows(UnsupportedOperationException.class, () -> position.events().add(buy(2, 5)));
    }
}