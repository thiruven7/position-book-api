package com.tradingplatform.positionbook.service;

import com.tradingplatform.positionbook.dto.TradeEventsRequest;
import com.tradingplatform.positionbook.dto.TradeEventsResponse;
import com.tradingplatform.positionbook.exception.BatchProcessingException;
import com.tradingplatform.positionbook.exception.PositionBookException;
import com.tradingplatform.positionbook.model.EventType;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;
import com.tradingplatform.positionbook.repository.PositionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 *
 */
@Service
@Slf4j
public class PositionBookService {

    private final PositionRepository repository;

    public PositionBookService(PositionRepository repository) {
        this.repository = repository;
    }

    /**
     * Process Trade Events
     *
     * @param tradeEventsRequest
     * @return
     */
    public synchronized TradeEventsResponse processEvents(TradeEventsRequest tradeEventsRequest) {
        List<TradeEvent> events = tradeEventsRequest.events();
        events.forEach(this::validateQuantity);

        int processed = 0;
        for (TradeEvent event : events) {
            try {
                applyEvent(event);
            } catch (PositionBookException pe) {
                throw new BatchProcessingException(processed, event.id(), pe);
            }
            processed++;
        }
        log.info("Processed {} trade event(s)", processed);
        return new TradeEventsResponse(processed, processed + " trade event(s) processed successfully");
    }

    /**
     * Get Position for the Given Account and Security
     *
     * @param account
     * @param security
     * @return
     */
    public Position getPosition(String account, String security) {
        return repository.findPosition(account, security).orElseThrow(() -> new PositionBookException(
                "No position found for account " + account + " and security " + security, HttpStatus.NOT_FOUND));
    }

    /**
     * A BUY or SELL needs a positive quantity. A CANCEL does not use one.
     */
    private void validateQuantity(TradeEvent event) {
        boolean needsQuantity = event.type() != EventType.CANCEL;
        if (needsQuantity && (event.quantity() == null || event.quantity() <= 0)) {
            throw new PositionBookException(
                    "Event " + event.id() + ": quantity must be a positive number for " + event.type(),
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void applyEvent(TradeEvent event) {
        if (event.type() == EventType.CANCEL) {
            cancelTrade(event);
        } else {
            recordTrade(event);
        }
    }

    /**
     * Handles a BUY or a SELL.
     */
    private void recordTrade(TradeEvent trade) {
        if (repository.findTrade(trade.id()).isPresent()) {
            throw new PositionBookException("A trade event with id " + trade.id() + " already exists",
                    HttpStatus.CONFLICT);
        }
        repository.saveTrade(trade);
        changePosition(trade.account(), trade.security(), quantityChangeOf(trade), trade);
        log.debug("Trade event has been recorded successfully for the failedEventId={}",
                trade.id());
    }

    /**
     * Handles a CANCEL. The account, security and quantity on the cancel are ignored. The
     * trade with the same id is looked up and its values are used instead.
     */
    private void cancelTrade(TradeEvent cancelEvent) {
        TradeEvent originalTrade = repository.findTrade(cancelEvent.id()).orElseThrow(
                () -> new PositionBookException("Cannot cancel: no trade event with id " + cancelEvent.id(),
                        HttpStatus.NOT_FOUND));
        if (repository.isCancelled(cancelEvent.id())) {
            throw new PositionBookException("Trade event with id " + cancelEvent.id() + " has already been cancelled",
                    HttpStatus.CONFLICT);
        }

        TradeEvent cancelRecord = new TradeEvent(originalTrade.id(), EventType.CANCEL, originalTrade.account(),
                originalTrade.security(), 0L);
        long undoOriginalTrade = -quantityChangeOf(originalTrade);
        changePosition(originalTrade.account(), originalTrade.security(), undoOriginalTrade, cancelRecord);
        repository.markCancelled(cancelEvent.id());
        log.debug("Trade event cancelled successfully for the failedEventId={}",
                cancelEvent.id());
    }

    /**
     * Adds the change to the position (creating it if needed) and records the event in its history.
     */
    private void changePosition(String account, String security, long quantityChange, TradeEvent event) {
        Position current = repository.findPosition(account, security).orElse(Position.empty(account, security));
        repository.savePosition(current.withChange(quantityChange, event));
    }

    /**
     * A BUY adds to the position and a SELL takes away from it.
     */
    private long quantityChangeOf(TradeEvent trade) {
        return switch (trade.type()) {
            case BUY -> trade.quantity();
            case SELL -> -trade.quantity();
            case CANCEL -> 0L;
        };
    }
}

