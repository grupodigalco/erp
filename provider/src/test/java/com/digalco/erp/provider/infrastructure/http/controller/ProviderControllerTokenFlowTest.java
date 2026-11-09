package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real flow: the wire token travels as a String, the domain factory owns its parsing and
 * an unknown token is a malformed payload (400 with the canonical ErrorResponse body).
 */
@SpringBootTest(classes = ProviderTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "erp.security.token=local-dev-token-change-me",
        "erp.adapter=wingest"
})
@DisplayName("ProviderController.sync (real flow: wire tokens rejected by the domain factory)")
class ProviderControllerTokenFlowTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ErpProviderGateway gateway;

    @MockitoBean
    LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    @MockitoBean
    LocatePostalCodeUseCase locatePostalCodeUseCase;

    @MockitoBean
    PaymentDaysValidatorPort paymentDaysValidatorPort;

    private static final String VALID_PAYLOAD = """
            {
              "identification": {
                "code": 3366,
                "country": {
                  "countryCode": "DE",
                  "name": "ALEMANIA"
                },
                "residenceType": "EU",
                "vatNumber": "146349520",
                "identificationType": "NIF_IVA",
                "personType": "LEGAL",
                "financialExpenseRate": 0.00,
                "taxInvestment": false,
                "legalName": "CHG-Meridian AG",
                "tradeName": "CHG-Meridian"
              },
              "commercial": {
                "providerType": "PROVIDER",
                "isoStatus": "NONE",
                "transportType": "PAID",
                "currencyCode": "EUR"
              },
              "paymentMethod": {
                "paymentMethod": "Transferencia Internac. UE"
              },
              "billingAddress": {
                "streetName": "Technologie- und Servicezentrum - Wasserweg 2",
                "city": "GROB-GERAU",
                "postalCode": "DE-64521",
                "province": "Hessen",
                "country": {
                  "countryCode": "DE",
                  "name": "ALEMANIA"
                }
              },
              "contact": {
                "phoneNumber": "497515030",
                "email": "christian.samorey@chg-meridian.com",
                "contactPersonFirstName": "Christian",
                "contactPersonLastName": "Samorey"
              },
              "registrationDate": "15-01-2024 09:30:00",
              "notes": "VIP",
              "active": true
            }
            """;

    @Test
    @DisplayName("an unknown providerType token → 400 with the canonical ErrorResponse body")
    void unknownProviderType_returns400() throws Exception {
        String payload = VALID_PAYLOAD.replace("\"providerType\": \"PROVIDER\"", "\"providerType\": \"XYZ\"");

        mvc.perform(post("/api/providers/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("providerType")))
                .andExpect(jsonPath("$.message").value(containsString("XYZ")));
    }

    @Test
    @DisplayName("an unknown isoStatus token → 400 with the canonical ErrorResponse body")
    void unknownIsoStatus_returns400() throws Exception {
        String payload = VALID_PAYLOAD.replace("\"isoStatus\": \"NONE\"", "\"isoStatus\": \"FOO\"");

        mvc.perform(post("/api/providers/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("isoStatus")))
                .andExpect(jsonPath("$.message").value(containsString("FOO")));
    }

    @Test
    @DisplayName("a valid payload → 200 (the wire shape of the tokens did not change)")
    void validPayload_returns200() throws Exception {
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("Transferencia Internac. UE", "Transferencia Internac. UE", false)));
        when(locatePostalCodeUseCase.locate(any(Country.class), anyString()))
                .thenReturn(new Result.Ok<>(new com.digalco.erp.shared.application.projection.PostalCodeProjection(
                        "DE-64521", "GROB-GERAU", "Hessen", "ALEMANIA", "DE")));
        when(gateway.save(any(Provider.class), any(PaymentMethodProjection.class), any()))
                .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

        mvc.perform(post("/api/providers/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commercial.providerType").value("PROVIDER"))
                .andExpect(jsonPath("$.commercial.isoStatus").value("NONE"));
    }
}
