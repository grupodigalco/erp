package com.digalco.erp.app;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Boots the whole application against the in-memory H2 stand-in with the test
// profile, so the SQL seed of data.sql is executed by the same code path that
// runs it locally. The seed is the only place where the canonical customer of
// the bridge is registered for the runtime, and a broken seed used to pass
// unnoticed because nothing loaded it.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("ErpBridgeApplication (the context loads and the SQL seed is applied)")
class ErpBridgeApplicationSmokeTest {

    private static final int CANONICAL_CUSTOMER_CODE = 205;

    private static final String CANONICAL_CUSTOMER_TRADE_NAME = "GRUPO DIGALCO";

    private static final String CANONICAL_CUSTOMER_NIF = "32659953E";

    private static final String CANONICAL_ARTICLE_SKU = "000100440";

    private static final String RECONDITIONED_COMPUTER_SKU = "HP00124";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void health_endpoint_returns_up() throws Exception {
        mvc.perform(get("/actuator/health"))
           .andExpect(status().isOk());
    }

    @Test
    void the_canonical_customer_of_the_seed_is_readable() {
        List<CanonicalCustomer> rows = jdbcTemplate.query(
                "SELECT CODCLI, NOMCOM, CIF FROM clientes WHERE CODCLI = ?",
                (rs, rowNum) -> new CanonicalCustomer(rs.getInt("CODCLI"), rs.getString("NOMCOM"),
                        rs.getString("CIF")),
                CANONICAL_CUSTOMER_CODE);

        assertThat(rows)
                .as("the canonical customer of the bridge is seeded by data.sql")
                .hasSize(1);
        assertThat(rows.get(0).tradeName()).isEqualTo(CANONICAL_CUSTOMER_TRADE_NAME);
        assertThat(rows.get(0).nif()).isEqualTo(CANONICAL_CUSTOMER_NIF);
    }

    private record CanonicalCustomer(int code, String tradeName, String nif) {
    }

    @Test
    void the_canonical_articles_of_the_seed_are_readable() {
        List<CanonicalArticle> rows = jdbcTemplate.query(
                "SELECT CODART, DES, CODFAM FROM articulo WHERE CODART IN (?, ?) ORDER BY CODART",
                (rs, rowNum) -> new CanonicalArticle(rs.getString("CODART"), rs.getString("DES"),
                        rs.getString("CODFAM")),
                CANONICAL_ARTICLE_SKU, RECONDITIONED_COMPUTER_SKU);

        assertThat(rows)
                .as("the canonical articles of the bridge are seeded by data.sql")
                .hasSize(2);
        assertThat(rows.get(0).code()).isEqualTo(CANONICAL_ARTICLE_SKU);
        assertThat(rows.get(0).description()).isEqualTo("Comodin");
        assertThat(rows.get(0).family()).isEqualTo("00001");
        assertThat(rows.get(1).code()).isEqualTo(RECONDITIONED_COMPUTER_SKU);
        assertThat(rows.get(1).description()).isEqualTo("Ordenador HP 8300 Elite USDT Reacondicionado");
        assertThat(rows.get(1).family()).isEqualTo("89150");
    }

    private record CanonicalArticle(String code, String description, String family) {
    }
}
