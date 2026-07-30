package com.digalco.erp.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Smoke test: load the full Spring context and confirm that the
 * {@code /actuator/health} endpoint is reachable.
 * <p>
 * Validates the Phase 0 pedagogical goal of ADR-001 §4: the multi-module
 * Maven build, the inter-module dependencies, the classpath, and the clean
 * boot are all wired correctly.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ErpBridgeApplicationSmokeTest {

    @Autowired
    MockMvc mvc;

    @Test
    void health_endpoint_returns_up() throws Exception {
        mvc.perform(get("/actuator/health"))
           .andExpect(status().isOk());
    }
}
