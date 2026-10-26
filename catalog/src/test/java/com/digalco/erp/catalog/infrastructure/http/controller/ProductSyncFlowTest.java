package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.ports.TechnicalError;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductMother;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProductTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("ProductController.sync (flujo real: use case + mapper + value objects)")
class ProductSyncFlowTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ErpCatalogGateway gateway;

    private static final String VALID_PAYLOAD = """
            {
              "sku": "PROD-0001",
              "name": "Taladro percutor 800W",
              "description": "Taladro percutor de 800 W con percusión",
              "warrantyDays": 24,
              "obsolete": false,
              "notes": "",
              "category": "HERRAMIENTAS",
              "type": "CATALOGO",
              "serialTracked": true,
              "intrastatCode": "1"
            }
            """;

    @Test
    @DisplayName("gateway Ok → 200 con el DTO rehidratado desde el dominio")
    void gatewayOk_returns200WithRehydratedDto() throws Exception {
        Product product = ProductMother.aValidProduct()
                .withDescription("Taladro percutor de 800 W con percusión")
                .withNotes("")
                .build();
        when(gateway.syncProduct(any(Product.class)))
                .thenReturn(new Result.Ok<>(product));

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("PROD-0001"))
                .andExpect(jsonPath("$.name").value("Taladro percutor 800W"))
                .andExpect(jsonPath("$.warrantyDays").value(24))
                .andExpect(jsonPath("$.type").value("CATALOGO"))
                .andExpect(jsonPath("$.category").value("HERRAMIENTAS"))
                .andExpect(jsonPath("$.intrastatCode").value("1"));
    }

    @Test
    @DisplayName("tipo de producto inválido → 422 (invariante real del value object)")
    void invalidProductType_returns422FromDomainInvariant() throws Exception {
        String invalidTypePayload = VALID_PAYLOAD.replace("\"CATALOGO\"", "\"INVALIDO\"");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidTypePayload))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("INVALIDO")));
    }

    @Test
    @DisplayName("gateway con fallo de persistencia → 503")
    void gatewayPersistenceFailure_returns503() throws Exception {
        when(gateway.syncProduct(any(Product.class)))
                .thenReturn(new Result.Error<>(new TechnicalError.PersistenceFailure("db down")));

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isServiceUnavailable());
    }
}
