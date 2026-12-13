package com.tradingplatform.positionbook.repository;

import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps everything in memory, as the brief requires. Nothing is written to a database
 * or a file, so all data is lost when the application stops.
 */
@Repository
public class InMemoryPositionRepository implements PositionRepository {

    private final Map<PositionKey, Position> positions = new ConcurrentHashMap<>();
    private final Map<Long, TradeEvent> trades = new ConcurrentHashMap<>();
    private final Set<Long> cancelledTradeIds = ConcurrentHashMap.newKeySet();

    @Override
    public Optional<Position> findPosition(String account, String security) {
        return Optional.ofNullable(positions.get(new PositionKey(account, security)));
    }

    @Override
    public void savePosition(Position position) {
        positions.put(new PositionKey(position.account(), position.security()), position);
    }

    @Override
    public Optional<TradeEvent> findTrade(long id) {
        return Optional.ofNullable(trades.get(id));
    }

    @Override
    public void saveTrade(TradeEvent trade) {
        trades.put(trade.id(), trade);
    }

    @Override
    public boolean isCancelled(long id) {
        return cancelledTradeIds.contains(id);
    }

    @Override
    public void markCancelled(long id) {
        cancelledTradeIds.add(id);
    }

    /**
     * One position is identified by the trading account and the security together.
     */
    private record PositionKey(String account, String security) {
    }
}