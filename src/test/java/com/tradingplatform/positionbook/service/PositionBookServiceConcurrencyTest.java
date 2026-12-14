package com.tradingplatform.positionbook.service;

import com.tradingplatform.positionbook.dto.TradeEventsRequest;
import com.tradingplatform.positionbook.model.EventType;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;
import com.tradingplatform.positionbook.repository.InMemoryPositionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Many threads post events for the same position at the same time. No update may be lost.
 */
class PositionBookServiceConcurrencyTest {

    private static final int THREADS = 8;
    private static final int EVENTS_PER_THREAD = 500;
    private static final long QUANTITY = 2;

    @Test
    @Timeout(30)
    @DisplayName("Concurrent requests on one position do not lose any update")
    void concurrentRequestsDoNotLoseUpdates() throws Exception {
        PositionBookService service = new PositionBookService(new InMemoryPositionRepository());
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            for (int thread = 0; thread < THREADS; thread++) {
                final long firstId = thread * 10_000L;
                futures.add(executor.submit(() -> {
                    startTogether.await();
                    for (int i = 1; i <= EVENTS_PER_THREAD; i++) {
                        service.processEvents(new TradeEventsRequest(List.of(
                                new TradeEvent(firstId + i, EventType.BUY, "ACC1", "SEC1", QUANTITY))));
                    }
                    return null;
                }));
            }

            startTogether.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS); // rethrows anything a thread threw
            }
        }

        Position position = service.getPosition("ACC1", "SEC1");
        assertEquals(THREADS * EVENTS_PER_THREAD * QUANTITY, position.quantity());
        assertEquals(THREADS * EVENTS_PER_THREAD, position.events().size());
    }
}

