package com.tradingplatform.positionbook.controller;

import com.tradingplatform.positionbook.dto.TradeEventsResponse;
import com.tradingplatform.positionbook.exception.BatchProcessingException;
import com.tradingplatform.positionbook.exception.PositionBookException;
import com.tradingplatform.positionbook.model.EventType;
import com.tradingplatform.positionbook.model.Position;
import com.tradingplatform.positionbook.model.TradeEvent;
import com.tradingplatform.positionbook.service.PositionBookService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the HTTP layer only: request mapping, validation and the error responses.
 * The service is mocked, so these tests do not check the business rules.
 */
@WebMvcTest(PositionBookController.class)
class PositionBookControllerTest {

    private static final String BASE = "/api/positionbook/v1";
    private static final String VALID_BODY = """
            {"events":[
              {"id":1,"type":"BUY","account":"ACC1","security":"SEC1","quantity":100},
              {"id":2,"type":"SELL","account":"ACC1","security":"SEC1","quantity":40}
            ]}
            """;
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private PositionBookService service;

    // POST /events: success

    @Test
    @DisplayName("POST with valid events returns 200 and the processed count")
    void postValidEvents() throws Exception {
        when(service.processEvents(any())).thenReturn(
                new TradeEventsResponse(2, "2 trade event(s) processed successfully"));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(2))
                .andExpect(jsonPath("$.message").value("2 trade event(s) processed successfully"));
    }

    @Test
    @DisplayName("A CANCEL without a quantity is accepted")
    void cancelWithoutQuantityIsAccepted() throws Exception {
        when(service.processEvents(any())).thenReturn(
                new TradeEventsResponse(1, "1 trade event(s) processed successfully"));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"type":"CANCEL","account":"ACC1","security":"SEC1"}]}
                                """))
                .andExpect(status().isOk());
    }

    // POST /events: request validation (service must not be called)

    @Test
    @DisplayName("A blank account is rejected with 400 and a field error")
    void blankAccountIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"type":"BUY","account":" ","security":"SEC1","quantity":10}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors['events[0].account']").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A blank security is rejected with 400 and a field error")
    void blankSecurityIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"type":"BUY","account":"ACC1","security":"","quantity":10}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['events[0].security']").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A missing type is rejected with 400")
    void missingTypeIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"account":"ACC1","security":"SEC1","quantity":10}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['events[0].type']").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A missing or non-positive id is rejected with 400")
    void invalidIdIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":0,"type":"BUY","account":"ACC1","security":"SEC1","quantity":10},
                                           {"type":"BUY","account":"ACC1","security":"SEC1","quantity":10}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['events[0].id']").exists())
                .andExpect(jsonPath("$.errors['events[1].id']").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("An empty list of events is rejected with 400")
    void emptyEventListIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content("{\"events\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['events']").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A null event inside the list is rejected with 400")
    void nullEventInListIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"events\":[null]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A type that is not BUY, SELL or CANCEL is rejected with 400")
    void unknownTypeIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"type":"HOLD","account":"ACC1","security":"SEC1","quantity":10}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("malformed")));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A decimal quantity is rejected with 400 and not rounded down")
    void decimalQuantityIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"events":[{"id":1,"type":"BUY","account":"ACC1","security":"SEC1","quantity":10.5}]}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("Broken JSON is rejected with 400")
    void brokenJsonIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content("{\"events\":["))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("A request with no body is rejected with 400")
    void missingBodyIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // POST /events: errors coming from the service

    @Test
    @DisplayName("A rule failing part-way returns its status with the failed event and the count applied")
    void batchFailureReturnsDetails() throws Exception {
        when(service.processEvents(any())).thenThrow(new BatchProcessingException(1, 2L,
                new PositionBookException("A trade event with id 2 already exists", HttpStatus.CONFLICT)));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("A trade event with id 2 already exists"))
                .andExpect(jsonPath("$.failedEventId").value(2))
                .andExpect(jsonPath("$.failedEventIndex").value(1))
                .andExpect(jsonPath("$.processed").value(1))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    @DisplayName("An unknown cancel returns 404")
    void unknownCancelReturnsNotFound() throws Exception {
        when(service.processEvents(any())).thenThrow(new BatchProcessingException(0, 1L,
                new PositionBookException("Cannot cancel: no trade event with id 1", HttpStatus.NOT_FOUND)));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.processed").value(0));
    }

    @Test
    @DisplayName("A business rule failure that is not tied to one event returns its own status")
    void plainBusinessExceptionReturnsItsStatus() throws Exception {
        when(service.processEvents(any())).thenThrow(
                new PositionBookException("Event 1: quantity must be a positive number for BUY",
                        HttpStatus.BAD_REQUEST));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Event 1: quantity must be a positive number for BUY"))
                .andExpect(jsonPath("$.failedEventId").doesNotExist());
    }

    @Test
    @DisplayName("An unexpected error returns 500 with a safe message and no internal detail")
    void unexpectedErrorReturns500() throws Exception {
        when(service.processEvents(any())).thenThrow(new IllegalStateException("secret internal detail"));

        mockMvc.perform(post(BASE + "/events").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(content().string(not(containsString("secret internal detail"))));
    }

    // GET /positions/{account}/{security}

    @Test
    @DisplayName("GET returns the position with its events")
    void getPositionReturnsQuantityAndEvents() throws Exception {
        TradeEvent buy = new TradeEvent(1L, EventType.BUY, "ACC1", "SEC1", 100L);
        TradeEvent cancel = new TradeEvent(1L, EventType.CANCEL, "ACC1", "SEC1", 0L);
        TradeEvent buyAgain = new TradeEvent(2L, EventType.BUY, "ACC1", "SEC1", 5L);
        Position position = Position.empty("ACC1", "SEC1")
                .withChange(100, buy).withChange(-100, cancel).withChange(5, buyAgain);
        when(service.getPosition("ACC1", "SEC1")).thenReturn(position);

        mockMvc.perform(get(BASE + "/positions/ACC1/SEC1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("ACC1"))
                .andExpect(jsonPath("$.security").value("SEC1"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.events", hasSize(3)))
                .andExpect(jsonPath("$.events[1].type").value("CANCEL"));
    }

    @Test
    @DisplayName("GET for a position that does not exist returns 404 with the error body")
    void getUnknownPositionReturnsNotFound() throws Exception {
        when(service.getPosition("ACC1", "SEC9")).thenThrow(new PositionBookException(
                "No position found for account ACC1 and security SEC9", HttpStatus.NOT_FOUND));

        mockMvc.perform(get(BASE + "/positions/ACC1/SEC9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("No position found for account ACC1 and security SEC9"));
    }

    @Test
    @DisplayName("GET with a blank path value returns 400")
    void blankPathValueIsRejected() throws Exception {
        mockMvc.perform(get(BASE + "/positions/{account}/{security}", " ", "SEC1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));

        verifyNoInteractions(service);
    }

    // Requests Spring itself rejects

    @Test
    @DisplayName("An unknown URL returns 404, not 500")
    void unknownUrlReturns404() throws Exception {
        mockMvc.perform(get(BASE + "/nothing-here"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A method that is not supported returns 405, not 500")
    void unsupportedMethodReturns405() throws Exception {
        mockMvc.perform(delete(BASE + "/events"))
                .andExpect(status().isMethodNotAllowed());
    }
}
