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

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
              "intrastatCode": "1",
              "vatType": "N"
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
                .andExpect(jsonPath("$.intrastatCode").value("1"))
                .andExpect(jsonPath("$.vatType").value("N"));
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
    @DisplayName("tipo de IVA inválido → 422 (invariante real del value object)")
    void invalidProductVatType_returns422FromDomainInvariant() throws Exception {
        String invalidVatTypePayload = VALID_PAYLOAD.replace("\"vatType\": \"N\"", "\"vatType\": \"X\"");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidVatTypePayload))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("X")));

        verify(gateway, never()).syncProduct(any(Product.class));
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

    @Test
    @DisplayName("sku por encima de los 20 caracteres → 422 (invariante real del value object)")
    void tooLongSku_returns422FromDomainInvariant() throws Exception {
        String tooLongSkuPayload = VALID_PAYLOAD.replace("\"PROD-0001\"", "\"" + "P".repeat(21) + "\"");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tooLongSkuPayload))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("20")));

        verify(gateway, never()).syncProduct(any(Product.class));
    }

    @Test
    @DisplayName("warrantyDays fuera de rango → 422 (invariante real del value object)")
    void outOfRangeWarrantyDays_returns422FromDomainInvariant() throws Exception {
        String outOfRangePayload = VALID_PAYLOAD.replace("\"warrantyDays\": 24", "\"warrantyDays\": 5000");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(outOfRangePayload))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("1826")));

        verify(gateway, never()).syncProduct(any(Product.class));
    }

    @Test
    @DisplayName("intrastatCode con formato inválido → 422 (invariante real del value object)")
    void invalidIntrastatCode_returns422FromDomainInvariant() throws Exception {
        String invalidIntrastatPayload = VALID_PAYLOAD.replace("\"intrastatCode\": \"1\"", "\"intrastatCode\": \"ABC\"");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidIntrastatPayload))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("eight digits")));

        verify(gateway, never()).syncProduct(any(Product.class));
    }

    @Test
    @DisplayName("campo obligatorio ausente → 400 antes de llegar al dominio")
    void absentRequiredField_returns400BeforeDomain() throws Exception {
        String absentSkuPayload = VALID_PAYLOAD.replace("\"sku\": \"PROD-0001\",", "\"sku\": null,");

        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(absentSkuPayload))
                .andExpect(status().isBadRequest());

        verify(gateway, never()).syncProduct(any(Product.class));
    }
}
