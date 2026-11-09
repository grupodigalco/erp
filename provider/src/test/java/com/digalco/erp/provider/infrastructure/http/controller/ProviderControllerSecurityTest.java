package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.dto.ProviderAddressDto;
import com.digalco.erp.provider.application.dto.ProviderCommercialDto;
import com.digalco.erp.provider.application.dto.ProviderContactDto;
import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.dto.ProviderIdentificationDto;
import com.digalco.erp.provider.application.dto.ProviderPaymentMethodDto;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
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

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProviderTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "erp.security.token=local-dev-token-change-me",
        "erp.adapter=wingest"
})
class ProviderControllerSecurityTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncProviderUseCase useCase;

    private ProviderDto echoedDto;

    @BeforeEach
    void setUp() {
        // The echoed provider is the real Wingest provider 3366 / CHG-Meridian AG.
        echoedDto = new ProviderDto(
                new ProviderIdentificationDto(
                        Provider3366.CODE,
                        new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                        ResidenceType.EU, Provider3366.VAT_NUMBER,
                        IdentificationType.NIF_IVA, PersonType.LEGAL,
                        null, BigDecimal.ZERO, false,
                        Provider3366.LEGAL_NAME, Provider3366.TRADE_NAME),
                new ProviderCommercialDto(
                        ProviderType.PROVIDER, IsoStatus.NONE,
                        null, TransportType.PAID, null, "EUR"),
                new ProviderPaymentMethodDto(Provider3366.PAYMENT_METHOD_NAME, null, null, null),
                new ProviderAddressDto(
                        null, Provider3366.STREET, null, null, null,
                        Provider3366.CITY, Provider3366.POSTAL_CODE, Provider3366.PROVINCE,
                        new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME)),
                new ProviderContactDto(
                        null, Provider3366.PHONE, null, null, null),
                null, null, true);
        when(useCase.execute(any())).thenReturn(new Result.Ok<>(echoedDto));
    }

    @Test
    void validTokenReturns200() throws Exception {
        // The canonical body is the real Wingest provider 3366 / CHG-Meridian AG.
        String body = """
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
                    "contactPersonFirstName": "Christian"
                  },
                  "registrationDate": "15-01-2024 09:30:00",
                  "active": true
                }
                """;
        mvc.perform(post("/api/providers/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post("/api/providers/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void badTokenReturns401() throws Exception {
        mvc.perform(post("/api/providers/sync")
                        .header("Authorization", "Bearer wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
