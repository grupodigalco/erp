package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProductTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
class ProductControllerSecurityTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncProductUseCase useCase;

    @BeforeEach
    void setUp() {
        when(useCase.execute(any())).thenReturn(new Result.Ok<>(new ProductDto(
                "PROD-0001",
                "Taladro percutor 800W",
                "Taladro percutor de 800 W con percusión",
                24,
                false,
                "",
                "HERRAMIENTAS",
                "CATALOG",
                true,
                "1",
                "STANDARD")));
    }

    private static final String BODY = """
            {
              "sku": "PROD-0001",
              "name": "Taladro percutor 800W",
              "description": "Taladro percutor de 800 W con percusión",
              "warrantyDays": 24,
              "obsolete": false,
              "notes": "",
              "category": "HERRAMIENTAS",
              "type": "CATALOG",
              "serialTracked": true,
              "intrastatCode": "1",
              "vatType": "STANDARD"
            }
            """;

    @Test
    void validTokenReturns200() throws Exception {
        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk());
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post("/api/products/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void badTokenReturns401() throws Exception {
        mvc.perform(post("/api/products/sync")
                        .header("Authorization", "Bearer wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }
}
