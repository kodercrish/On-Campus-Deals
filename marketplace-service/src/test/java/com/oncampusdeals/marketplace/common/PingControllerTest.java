package com.oncampusdeals.marketplace.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Smoke test. @WebMvcTest starts only the web layer, so it needs
 * no database and runs anywhere (laptop or Jenkins).
 */
@WebMvcTest(PingController.class)
class PingControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void pingAnswersOk() throws Exception {
        mvc.perform(get("/api/listings/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("marketplace-service"))
                .andExpect(jsonPath("$.status").value("ok"));
    }
}
