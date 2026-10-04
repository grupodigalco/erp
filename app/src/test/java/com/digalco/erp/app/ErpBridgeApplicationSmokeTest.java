package com.digalco.erp.app;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Disabled("Requires an active ERP adapter (erp.customer.adapter); "
        + "no adapter exists yet. See ADR-004 §2.3.")
class ErpBridgeApplicationSmokeTest {

    @Autowired
    MockMvc mvc;

    @Test
    void health_endpoint_returns_up() throws Exception {
        mvc.perform(get("/actuator/health"))
           .andExpect(status().isOk());
    }
}
