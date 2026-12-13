package com.tradingplatform.positionbook.repository;

import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;

import java.util.Optional;

/**
 * Storage for positions and trades.
 */
public interface PositionRepository {

    Optional<Position> findPosition(String account, String security);

    void savePosition(Position position);

    /** Finds an earlier BUY or SELL by its id. */
    Optional<TradeEvent> findTrade(long id);

    void saveTrade(TradeEvent trade);

    boolean isCancelled(long id);

    void markCancelled(long id);
}

