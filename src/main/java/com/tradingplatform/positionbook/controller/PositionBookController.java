package com.tradingplatform.positionbook.controller;

import com.tradingplatform.positionbook.dto.TradeEventsRequest;
import com.tradingplatform.positionbook.dto.TradeEventsResponse;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.service.PositionBookService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    /**
     * Process the trade events
     *
     * @param tradeEventRequest trade events
     * @return TradeEventsResponse
     */
    @PostMapping("/events")
    public ResponseEntity<TradeEventsResponse> processTradeEvents(
            @RequestBody @Valid TradeEventsRequest tradeEventRequest) {
        log.info("Received {} trade event(s)", tradeEventRequest.events().size());
        return ResponseEntity.ok(positionBookService.processEvents(tradeEventRequest));
    }

    /**
     * Retrieve a particular position
     *
     * @param account  account id
     * @param security tradable asset (banknotes, bonds, stocks, etc.)
     * @return Position
     */
    @GetMapping("/positions/{account}/{security}")
    public ResponseEntity<Position> getPosition(@PathVariable @NotBlank String account,
                                                @PathVariable @NotBlank String security) {
        log.info("Position requested for account={} security={}", account, security);
        return ResponseEntity.ok(positionBookService.getPosition(account, security));
    }
}
