package com.tradingplatform.positionbook.controller;

import com.tradingplatform.positionbook.dto.TradeEventsRequest;
import com.tradingplatform.positionbook.dto.TradeEventsResponse;
import com.tradingplatform.positionbook.service.PositionBookService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller to process trade events and retrieve security positions.
 */
@RestController
@RequestMapping("/api/positionbook/v1")
@Slf4j
public class PositionBookController {

    private final PositionBookService positionBookService;

    public PositionBookController(PositionBookService positionBookService) {
        this.positionBookService = positionBookService;
    }

    @PostMapping("/events")
    public ResponseEntity<TradeEventsResponse> processTradeEvents(@RequestBody @Valid TradeEventsRequest tradeEventRequest) {
        log.info("Received {} trade event(s)", tradeEventRequest.events().size());
        return ResponseEntity.status(HttpStatus.OK).body(positionBookService.processEvents(tradeEventRequest));
    }
}
