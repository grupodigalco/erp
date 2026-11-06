package com.digalco.erp.app;

import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatRateDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

    @Autowired
    ObjectMapper objectMapper;

    @Value("${erp.security.token}")
    String token;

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

    @Test
    void a_sales_note_pointing_to_the_unpadded_payment_method_of_the_seed_is_synchronized_and_answers_the_persisted_note()
            throws Exception {
        SalesNoteDto dto = new SalesNoteDto(
                2026,
                "MAIN",
                9001,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 20),
                        LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(CANONICAL_CUSTOMER_CODE, CANONICAL_CUSTOMER_TRADE_NAME),
                null,
                new SalesNotePaymentMethodDto("Recibo a la Vista", List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("RE", "NONE",
                        List.of(new SalesNoteVatRateDto("STANDARD", new BigDecimal("21.00"))), null),
                new SalesNoteTotalsDto(new BigDecimal("1375.00"), new BigDecimal("288.75"),
                        new BigDecimal("0.00"), new BigDecimal("1663.75"),
                        List.of(new SalesNoteVatBreakdownLineDto("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("1375.00"), new BigDecimal("288.75"),
                                new BigDecimal("1663.75")))),
                null,
                new SalesNoteObservationsDto(null, null),
                new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000")),
                List.of(
                        line(1, "STANDALONE", null, "HP00156", "800.00", "1200.00"),
                        line(2, "WORKSHOP_EXTENSION", 1, "AMP00014", "20.00", "60.00"),
                        line(3, "WARRANTY_EXTENSION", 1, "AMP00025", "10.00", "90.00"),
                        line(4, "STANDALONE", null, "TECUSB", "8.00", "25.00")));

        String body = objectMapper.writeValueAsString(dto);

        mvc.perform(post("/api/sales-notes/sync")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                // The body is the note rehydrated from the persistence layer, not the request echoed
                // back: Wingest stores the fiscal year with two digits, so the answer carries the
                // two digit exercise of the persisted row (ADR-037).
                .andExpect(jsonPath("$.exercise").value(26))
                .andExpect(jsonPath("$.series").value("MAIN"))
                .andExpect(jsonPath("$.number").value(9001))
                .andExpect(jsonPath("$.customer.code").value(CANONICAL_CUSTOMER_CODE))
                .andExpect(jsonPath("$.currency.currency").value("EUR"))
                .andExpect(jsonPath("$.totals.total").value(1663.75))
                .andExpect(jsonPath("$.lines.length()").value(4))
                .andExpect(jsonPath("$.lines[0].sku").value("HP00156"))
                .andExpect(jsonPath("$.lines[1].hierarchy.role").value("WORKSHOP_EXTENSION"))
                .andExpect(jsonPath("$.lines[1].hierarchy.parentLineNumber").value(1))
                .andExpect(jsonPath("$.lines[2].hierarchy.role").value("WARRANTY_EXTENSION"))
                .andExpect(jsonPath("$.lines[3].sku").value("TECUSB"))
                .andExpect(jsonPath("$.paymentMethod.paymentMethod").isNotEmpty());
    }

    private static SalesNoteLineDto line(int lineNumber, String role, Integer parentLineNumber, String sku,
                                         String unitCost, String unitPrice) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(lineNumber, role, parentLineNumber, null),
                sku,
                "Article " + sku,
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1.000"),
                new SalesNoteWarrantyDto("NONE", 0),
                new SalesNoteLinePricingDto(new BigDecimal(unitCost), new BigDecimal(unitPrice), null),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
    }
}
