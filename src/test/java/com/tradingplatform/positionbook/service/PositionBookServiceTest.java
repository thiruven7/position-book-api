package com.tradingplatform.positionbook.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import com.tradingplatform.positionbook.dto.TradeEventsRequest;
import com.tradingplatform.positionbook.dto.TradeEventsResponse;
import com.tradingplatform.positionbook.exception.BatchProcessingException;
import com.tradingplatform.positionbook.exception.PositionBookException;
import com.tradingplatform.positionbook.model.EventType;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;
import com.tradingplatform.positionbook.repository.PositionRepository;

/**
 * Test class to test the business rules in PositionBookService. The repository is mocked,
 * so each test checks the decisions the service makes and what it asks the repository to store.
 */
@ExtendWith(MockitoExtension.class)
class PositionBookServiceTest {

    private static final String ACCOUNT = "ACC1";
    private static final String SECURITY = "SEC1";

    @InjectMocks
    private PositionBookService positionBookService;

    @Mock
    private PositionRepository positionRepository;

    @Captor
    private ArgumentCaptor<Position> positionCaptor;


    private static TradeEvent buy(long id, String account, String security, Long quantity) {
        return new TradeEvent(id, EventType.BUY, account, security, quantity);
    }

    // helpers
    private static TradeEvent sell(long id, String account, String security, Long quantity) {
        return new TradeEvent(id, EventType.SELL, account, security, quantity);
    }

    private static TradeEvent cancel(long id, String account, String security, Long quantity) {
        return new TradeEvent(id, EventType.CANCEL, account, security, quantity);
    }

    private static TradeEventsRequest request(TradeEvent... events) {
        return new TradeEventsRequest(List.of(events));
    }

    // BUY and SELL Trade Event

    /**
     * Verifies a BUY creates a new position when none exists
     */
    @Test
    @DisplayName("A BUY creates a new position when none exists")
    void testProcessBuyCreatesNewPosition() {

        // given
        TradeEvent trade = buy(1, ACCOUNT, SECURITY, 100L);

        // when
        positionBookService.processEvents(request(trade));

        // then
        verify(positionRepository).saveTrade(trade);
        verify(positionRepository).savePosition(positionCaptor.capture());
        Position saved = positionCaptor.getValue();
        assertEquals(100, saved.quantity());
        assertEquals(List.of(trade), saved.events());
    }

    /**
     * Verifies a BUY adds to an existing position and keeps the earlier event
     */
    @Test
    @DisplayName("A BUY adds to an existing position and keeps the earlier event")
    void testProcessBuyAddsToExistingPosition() {

        // given
        TradeEvent firstBuy = buy(1, ACCOUNT, SECURITY, 100L);
        Position existing = Position.empty(ACCOUNT, SECURITY).withChange(100, firstBuy);
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(existing));
        TradeEvent secondBuy = buy(2, ACCOUNT, SECURITY, 50L);

        // when
        positionBookService.processEvents(request(secondBuy));

        // then
        verify(positionRepository).savePosition(positionCaptor.capture());
        Position saved = positionCaptor.getValue();
        assertEquals(150, saved.quantity());
        assertEquals(List.of(firstBuy, secondBuy), saved.events());
    }

    /**
     * Verifies a SELL reduces an existing position
     */
    @Test
    @DisplayName("A SELL reduces an existing position")
    void testProcessSellReducesPosition() {

        // given
        TradeEvent buy = buy(10, ACCOUNT, SECURITY, 100L);
        Position existing = Position.empty(ACCOUNT, SECURITY).withChange(100, buy);
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(existing));
        TradeEvent sell = sell(11, ACCOUNT, SECURITY, 50L);

        // when
        positionBookService.processEvents(request(sell));

        // then
        verify(positionRepository).savePosition(positionCaptor.capture());
        assertEquals(50, positionCaptor.getValue().quantity());
    }

    /**
     * Verifies a SELL larger than the holding makes the position negative
     */
    @Test
    @DisplayName("A SELL larger than the holding makes the position negative")
    void testProcessSellBelowZeroGoesNegative() {

        // given
        TradeEvent sell = sell(1, ACCOUNT, SECURITY, 30L);

        // when
        positionBookService.processEvents(request(sell));

        // then
        verify(positionRepository).savePosition(positionCaptor.capture());
        assertEquals(-30, positionCaptor.getValue().quantity());
    }

    /**
     * Verifies the response reports how many events were processed
     */
    @Test
    @DisplayName("The response reports how many events were processed")
    void testProcessEventsReturnsProcessedCount() {

        // given
        TradeEventsRequest request = request(buy(1, "ACC1", "SEC1", 10L), sell(2, "ACC2", "SEC2", 5L));

        // when
        TradeEventsResponse response = positionBookService.processEvents(request);

        // then
        assertEquals(2, response.processed());
        assertEquals("2 trade event(s) processed successfully", response.message());
        verify(positionRepository, times(2)).savePosition(any());
    }

    /**
     * Verifies a BUY or SELL with an id that already exists is rejected with 409 and stores nothing
     */
    @Test
    @DisplayName("A duplicate trade id is rejected with 409 and stores nothing")
    void testProcessTradeWithDuplicateIdIsRejected() {

        // when
        when(positionRepository.findTrade(1L)).thenReturn(Optional.of(buy(1, ACCOUNT, SECURITY, 10L)));
        BatchProcessingException exception = assertThrows(BatchProcessingException.class,
                () -> positionBookService.processEvents(request(sell(1, "ACC2", "SEC2", 5L))));

        // then
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(1, exception.getEventId());
        verify(positionRepository, never()).saveTrade(any());
        verify(positionRepository, never()).savePosition(any());
    }

    // CANCEL Trade Event

    /**
     * Verifies a CANCEL uses the original trade's account and security,
     * ignoring the account and security values contained in the cancel event.
     */
    @Test
    @DisplayName("A cancel reverses the original BUY using its account and security")
    void testCancelBuyReversesPositionUsingOriginalTrade() {

        // given
        TradeEvent originalBuy = buy(1, ACCOUNT, SECURITY, 100L);
        Position existing = Position.empty(ACCOUNT, SECURITY).withChange(100, originalBuy);
        when(positionRepository.findTrade(1L)).thenReturn(Optional.of(originalBuy));
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(existing));
        TradeEvent cancel = cancel(1, "ACC2", "SEC2", 999L);

        // when
        positionBookService.processEvents(request(cancel));

        // then
        verify(positionRepository).savePosition(positionCaptor.capture());
        Position saved = positionCaptor.getValue();
        assertEquals(0, saved.quantity());
        assertEquals(2, saved.events().size());
        TradeEvent cancelRecord = saved.events().get(1);
        assertEquals(EventType.CANCEL, cancelRecord.type());
        assertEquals(ACCOUNT, cancelRecord.account());
        assertEquals(SECURITY, cancelRecord.security());
        verify(positionRepository).markCancelled(1L);
        verify(positionRepository, never()).findPosition("ACC2", "SEC2");
    }

    /**
     * Verifies cancelling a SELL puts the quantity back
     */
    @Test
    @DisplayName("Cancelling a SELL puts the quantity back")
    void testCancelSellRestoresQuantity() {

        // given
        TradeEvent originalSell = sell(11, ACCOUNT, SECURITY, 50L);
        Position existing = Position.empty(ACCOUNT, SECURITY)
                .withChange(100, buy(10, ACCOUNT, SECURITY, 100L))
                .withChange(-50, originalSell);
        when(positionRepository.findTrade(11L)).thenReturn(Optional.of(originalSell));
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(existing));

        // when
        positionBookService.processEvents(request(cancel(11, ACCOUNT, SECURITY, 0L)));

        // then
        verify(positionRepository).savePosition(positionCaptor.capture());
        assertEquals(100, positionCaptor.getValue().quantity());
    }

    /**
     * Verifies a cancel does not need a quantity
     */
    @Test
    @DisplayName("A cancel does not need a quantity")
    void testCancelWithoutQuantityIsAccepted() {

        // given
        TradeEvent originalBuy = buy(1, ACCOUNT, SECURITY, 100L);
        Position existing = Position.empty(ACCOUNT, SECURITY).withChange(100, originalBuy);
        when(positionRepository.findTrade(1L)).thenReturn(Optional.of(originalBuy));
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(existing));

        // when
        positionBookService.processEvents(request(cancel(1, ACCOUNT, SECURITY, null)));

        // then
        verify(positionRepository).markCancelled(1L);
    }

    /**
     * Verifies cancelling a trade that does not exist is rejected with 404 and changes nothing
     */
    @Test
    @DisplayName("Cancelling an unknown trade is rejected with 404")
    void testCancelUnknownTradeIsRejected() {

        // when
        BatchProcessingException exception = assertThrows(BatchProcessingException.class,
                () -> positionBookService.processEvents(request(cancel(99, ACCOUNT, SECURITY, 0L))));

        // then
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals(0, exception.getProcessed());
        verify(positionRepository, never()).savePosition(any());
        verify(positionRepository, never()).markCancelled(anyLong());
    }

    /**
     * Verifies cancelling the same trade twice is rejected with 409 and is not reversed twice
     */
    @Test
    @DisplayName("Cancelling the same trade twice is rejected with 409")
    void testCancelAlreadyCancelledTradeIsRejected() {

        // given
        when(positionRepository.findTrade(1L)).thenReturn(Optional.of(buy(1, ACCOUNT, SECURITY, 100L)));
        when(positionRepository.isCancelled(1L)).thenReturn(true);

        // when
        BatchProcessingException exception = assertThrows(BatchProcessingException.class,
                () -> positionBookService.processEvents(request(cancel(1, ACCOUNT, SECURITY, 0L))));

        // then
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(positionRepository, never()).savePosition(any());
        verify(positionRepository, never()).markCancelled(anyLong());
    }

    // Quantity Validation

    /**
     * Verifies a BUY or SELL with a zero, negative or missing quantity is rejected with 400
     * before the repository is used
     */
    @Test
    @DisplayName("A zero, negative or missing quantity is rejected with 400 before the repository is used")
    void testInvalidQuantityIsRejectedBeforeRepositoryIsUsed() {

        // when
        PositionBookException zero = assertThrows(PositionBookException.class,
                () -> positionBookService.processEvents(request(buy(1, ACCOUNT, SECURITY, 0L))));
        assertThrows(PositionBookException.class,
                () -> positionBookService.processEvents(request(sell(2, ACCOUNT, SECURITY, -5L))));
        assertThrows(PositionBookException.class,
                () -> positionBookService.processEvents(request(buy(3, ACCOUNT, SECURITY, null))));

        // then
        assertEquals(HttpStatus.BAD_REQUEST, zero.getStatus());
        verifyNoInteractions(positionRepository);
    }

    /**
     * Verifies a bad quantity anywhere in the request rejects the whole request, so even the
     * valid event before it is not applied
     */
    @Test
    @DisplayName("A bad quantity anywhere in the request rejects the whole request")
    void testBadQuantityLaterInRequestRejectsWholeRequest() {

        // when
        assertThrows(PositionBookException.class, () -> positionBookService.processEvents(
                request(buy(1, ACCOUNT, SECURITY, 10L), buy(2, ACCOUNT, SECURITY, 0L))));

        // then
        verifyNoInteractions(positionRepository);
    }

    // Failure part-way through a request

    /**
     * Verifies a rule failing part-way keeps the earlier events, skips the later ones and
     * reports which event failed and how many were applied
     */
    @Test
    @DisplayName("A failure part-way keeps earlier events, skips later ones and reports the failed event")
    void testFailureInTheMiddleKeepsEarlierEventsAndSkipsLaterOnes() {

        // given
        TradeEvent first = buy(1, ACCOUNT, SECURITY, 10L);
        TradeEvent duplicate = buy(2, ACCOUNT, SECURITY, 3L);
        TradeEvent third = buy(3, ACCOUNT, SECURITY, 5L);
        // the first lookup finds nothing, the second finds an existing trade with the same id
        when(positionRepository.findTrade(anyLong())).thenReturn(Optional.empty(), Optional.of(duplicate));

        // when
        BatchProcessingException exception = assertThrows(BatchProcessingException.class,
                () -> positionBookService.processEvents(request(first, duplicate, third)));

        // then
        assertEquals(1, exception.getEventIndex());
        assertEquals(2, exception.getEventId());
        assertEquals(1, exception.getProcessed());
        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(positionRepository).saveTrade(first);
        verify(positionRepository, never()).saveTrade(third);
        verify(positionRepository, times(1)).savePosition(any());
    }

    // Get Position

    /**
     * Verifies the position is returned when it exists
     */
    @Test
    @DisplayName("getPosition returns the position when it exists")
    void testGetPositionReturnsExistingPosition() {

        // given
        Position position = Position.empty(ACCOUNT, SECURITY).withChange(10, buy(1, ACCOUNT, SECURITY, 10L));
        when(positionRepository.findPosition(ACCOUNT, SECURITY)).thenReturn(Optional.of(position));

        // when
        Position result = positionBookService.getPosition(ACCOUNT, SECURITY);

        // then
        assertEquals(position, result);
    }

    /**
     * Verifies asking for a position that has no events gives 404
     */
    @Test
    @DisplayName("getPosition gives 404 when there are no events")
    void testGetPositionThrowsWhenNotFound() {

        // when
        PositionBookException exception = assertThrows(PositionBookException.class,
                () -> positionBookService.getPosition(ACCOUNT, "SEC9"));

        // then
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("No position found for account ACC1 and security SEC9", exception.getMessage());
    }
}

