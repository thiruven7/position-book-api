package com.tradingplatform.positionbook.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.tradingplatform.positionbook.model.EventType;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;

/**
 * Test class to test the in-memory storage of positions and trades.
 */
class InMemoryPositionRepositoryTest {

    private InMemoryPositionRepository repository;

    private static TradeEvent buy(long id, String account, String security, long quantity) {
        return new TradeEvent(id, EventType.BUY, account, security, quantity);
    }

    @BeforeEach
    void setUp() {
        repository = new InMemoryPositionRepository();
    }

    /**
     * Verifies a position that was never saved is not found
     */
    @Test
    @DisplayName("A position that was never saved is not found")
    void testFindPositionWhenNothingSaved() {

        // when
        Optional<Position> result = repository.findPosition("ACC1", "SEC1");

        // then
        assertTrue(result.isEmpty());
    }

    /**
     * Verifies a saved position can be found again
     */
    @Test
    @DisplayName("A saved position can be found again")
    void testSaveAndFindPosition() {

        // given
        Position position = Position.empty("ACC1", "SEC1").withChange(100, buy(1, "ACC1", "SEC1", 100));

        // when
        repository.savePosition(position);

        // then
        assertEquals(Optional.of(position), repository.findPosition("ACC1", "SEC1"));
    }

    /**
     * Verifies the account and the security together identify a position, so different
     * combinations do not overwrite each other
     */
    @Test
    @DisplayName("Account and security together identify a position")
    void testPositionsAreKeptSeparatelyPerAccountAndSecurity() {

        // given
        repository.savePosition(Position.empty("ACC1", "SEC1").withChange(10, buy(1, "ACC1", "SEC1", 10)));
        repository.savePosition(Position.empty("ACC1", "SEC2").withChange(20, buy(2, "ACC1", "SEC2", 20)));
        repository.savePosition(Position.empty("ACC2", "SEC1").withChange(30, buy(3, "ACC2", "SEC1", 30)));

        // then
        assertEquals(10, repository.findPosition("ACC1", "SEC1").orElseThrow().quantity());
        assertEquals(20, repository.findPosition("ACC1", "SEC2").orElseThrow().quantity());
        assertEquals(30, repository.findPosition("ACC2", "SEC1").orElseThrow().quantity());
    }

    /**
     * Verifies saving a position again replaces the old one
     */
    @Test
    @DisplayName("Saving a position again replaces the old one")
    void testSavingAgainReplacesThePosition() {

        // given
        Position first = Position.empty("ACC1", "SEC1").withChange(10, buy(1, "ACC1", "SEC1", 10));
        Position second = first.withChange(5, buy(2, "ACC1", "SEC1", 5));

        // when
        repository.savePosition(first);
        repository.savePosition(second);

        // then
        assertEquals(Optional.of(second), repository.findPosition("ACC1", "SEC1"));
    }

    /**
     * Verifies a saved trade can be found by its id, and an unknown id is not found
     */
    @Test
    @DisplayName("A saved trade can be found by its id")
    void testSaveAndFindTrade() {

        // given
        TradeEvent trade = buy(7, "ACC1", "SEC1", 10);

        // when
        repository.saveTrade(trade);

        // then
        assertEquals(Optional.of(trade), repository.findTrade(7));
        assertTrue(repository.findTrade(8).isEmpty());
    }

    /**
     * Verifies a trade is only reported as cancelled after it has been marked
     */
    @Test
    @DisplayName("A trade is only cancelled after it has been marked")
    void testMarkCancelled() {

        // given
        assertFalse(repository.isCancelled(1));

        // when
        repository.markCancelled(1);

        // then
        assertTrue(repository.isCancelled(1));
        assertFalse(repository.isCancelled(2));
    }
}
