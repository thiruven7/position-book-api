package com.tradingplatform.positionbook.acceptance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real application (controller, service and repository together) and replays the
 * four example event streams from the exercise brief through the POST and GET endpoints.
 * Each test starts with an empty position book.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PositionBookAcceptanceTest {

    private static final String BASE = "/api/positionbook/v1";

    @Autowired
    private MockMvc mockMvc;

    private static String event(int id, String type, String account, String security, int quantity) {
        return "{\"id\":" + id + ",\"type\":\"" + type + "\",\"account\":\"" + account
                + "\",\"security\":\"" + security + "\",\"quantity\":" + quantity + "}";
    }

    private ResultActions postEvents(String eventsJson) throws Exception {
        return mockMvc.perform(post(BASE + "/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"events\":[" + eventsJson + "]}"));
    }

    private ResultActions getPosition(String account, String security) throws Exception {
        return mockMvc.perform(get(BASE + "/positions/" + account + "/" + security));
    }

    // The four samples from the brief

    @Test
    @DisplayName("Sample 1: buying securities")
    void sample1() throws Exception {
        postEvents(event(1, "BUY", "ACC1", "SEC1", 100) + "," + event(2, "BUY", "ACC1", "SEC1", 50))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(2));

        getPosition("ACC1", "SEC1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(150))
                .andExpect(jsonPath("$.events[*].id", contains(1, 2)))
                .andExpect(jsonPath("$.events[*].type", contains("BUY", "BUY")));
    }

    @Test
    @DisplayName("Sample 2: buying different securities")
    void sample2() throws Exception {
        postEvents(event(3, "BUY", "ACC1", "SEC1", 12) + ","
                + event(4, "BUY", "ACC1", "SECXYZ", 50) + ","
                + event(5, "BUY", "ACC2", "SECXYZ", 33) + ","
                + event(6, "BUY", "ACC1", "SEC1", 20))
                .andExpect(status().isOk());

        getPosition("ACC1", "SEC1")
                .andExpect(jsonPath("$.quantity").value(32))
                .andExpect(jsonPath("$.events[*].id", contains(3, 6)));
        getPosition("ACC1", "SECXYZ")
                .andExpect(jsonPath("$.quantity").value(50))
                .andExpect(jsonPath("$.events[*].id", contains(4)));
        getPosition("ACC2", "SECXYZ")
                .andExpect(jsonPath("$.quantity").value(33))
                .andExpect(jsonPath("$.events[*].id", contains(5)));
    }

    @Test
    @DisplayName("Sample 3: buying and selling securities")
    void sample3() throws Exception {
        postEvents(event(10, "BUY", "ACC1", "SEC1", 100) + "," + event(11, "SELL", "ACC1", "SEC1", 50))
                .andExpect(status().isOk());

        getPosition("ACC1", "SEC1")
                .andExpect(jsonPath("$.quantity").value(50))
                .andExpect(jsonPath("$.events[*].type", contains("BUY", "SELL")));
    }

    @Test
    @DisplayName("Sample 4: cancelling events")
    void sample4() throws Exception {
        postEvents(event(21, "BUY", "ACC1", "SEC1", 100) + ","
                + event(21, "CANCEL", "ACC1", "SEC1", 0) + ","
                + event(22, "BUY", "ACC1", "SEC1", 5))
                .andExpect(status().isOk());

        getPosition("ACC1", "SEC1")
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.events", hasSize(3)))
                .andExpect(jsonPath("$.events[*].id", contains(21, 21, 22)))
                .andExpect(jsonPath("$.events[*].type", contains("BUY", "CANCEL", "BUY")));
    }

    // The same flows across separate requests

    @Test
    @DisplayName("Events sent in separate requests build up the same position")
    void separateRequestsBuildTheSamePosition() throws Exception {
        postEvents(event(1, "BUY", "ACC1", "SEC1", 100)).andExpect(status().isOk());
        postEvents(event(2, "SELL", "ACC1", "SEC1", 40)).andExpect(status().isOk());
        postEvents(event(2, "CANCEL", "ACC1", "SEC1", 0)).andExpect(status().isOk());

        getPosition("ACC1", "SEC1")
                .andExpect(jsonPath("$.quantity").value(100))
                .andExpect(jsonPath("$.events", hasSize(3)));
    }

    // Errors end to end

    @Test
    @DisplayName("A duplicate id returns 409 and the earlier event stays applied")
    void duplicateIdEndToEnd() throws Exception {
        postEvents(event(1, "BUY", "ACC1", "SEC1", 10)).andExpect(status().isOk());

        postEvents(event(2, "BUY", "ACC1", "SEC1", 5) + "," + event(1, "BUY", "ACC1", "SEC1", 7))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.failedEventId").value(1))
                .andExpect(jsonPath("$.failedEventIndex").value(1))
                .andExpect(jsonPath("$.processed").value(1));

        getPosition("ACC1", "SEC1").andExpect(jsonPath("$.quantity").value(15));
    }

    @Test
    @DisplayName("Cancelling an unknown trade returns 404")
    void unknownCancelEndToEnd() throws Exception {
        postEvents(event(99, "CANCEL", "ACC1", "SEC1", 0))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.processed").value(0));
    }

    @Test
    @DisplayName("Cancelling the same trade twice returns 409 and does not reverse it twice")
    void secondCancelEndToEnd() throws Exception {
        postEvents(event(1, "BUY", "ACC1", "SEC1", 100) + "," + event(1, "CANCEL", "ACC1", "SEC1", 0))
                .andExpect(status().isOk());

        postEvents(event(1, "CANCEL", "ACC1", "SEC1", 0)).andExpect(status().isConflict());

        getPosition("ACC1", "SEC1").andExpect(jsonPath("$.quantity").value(0));
    }

    @Test
    @DisplayName("A zero quantity rejects the whole request and nothing is applied")
    void badQuantityEndToEnd() throws Exception {
        postEvents(event(1, "BUY", "ACC1", "SEC1", 10) + "," + event(2, "BUY", "ACC1", "SEC1", 0))
                .andExpect(status().isBadRequest());

        getPosition("ACC1", "SEC1").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Asking for a position that does not exist returns 404")
    void unknownPositionEndToEnd() throws Exception {
        getPosition("ACC1", "SEC1")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No position found for account ACC1 and security SEC1"));
    }
}
