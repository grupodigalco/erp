package com.digalco.erp.customer.infrastructure.http.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security tests for the OpenAPI documentation endpoints. Swagger UI and
 * {@code /v3/api-docs} must demand HTTP Basic credentials that match the same
 * shared secret used by API clients as a Bearer token; anonymous probes must
 * fail with 401 so the contract is not visible to random visitors.
 * <p>
 * The Basic header is built manually with {@link Base64} to avoid pulling
 * {@code spring-security-test} (which Spring Boot 4.x no longer ships with
 * {@code spring-boot-starter-test}).
 */
@SpringBootTest(classes = CustomerTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
class SwaggerSecurityTest {

    private static final String USERNAME = "docs-viewer";
    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    private static String basic(String user, String password) {
        String value = Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
        return "Basic " + value;
    }

    @Test
    void anonymousOnApiDocsIs401() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void basicAuthWithValidTokenReachesApiDocs() throws Exception {
        mvc.perform(get("/v3/api-docs").header("Authorization", basic(USERNAME, TOKEN)))
                .andExpect(status().isOk());
    }

    @Test
    void basicAuthWithWrongPasswordIs401() throws Exception {
        mvc.perform(get("/v3/api-docs").header("Authorization", basic(USERNAME, "wrong-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void basicAuthWithUnknownUserIs401() throws Exception {
        mvc.perform(get("/v3/api-docs").header("Authorization", basic("not-a-known-user", TOKEN)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void basicAuthWithValidTokenReachesApiDocsYaml() throws Exception {
        mvc.perform(get("/v3/api-docs.yaml").header("Authorization", basic(USERNAME, TOKEN)))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousOnDocsReturnsBasicChallenge() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate",
                        "Basic realm=\"erp-bridge-docs\", charset=\"UTF-8\""));
    }

    @Test
    void anonymousOnApiDoesNotExposeBasicChallenge() throws Exception {
        mvc.perform(get("/api/customers/sync"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }
}
