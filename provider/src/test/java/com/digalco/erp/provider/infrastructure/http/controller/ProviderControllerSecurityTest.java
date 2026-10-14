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
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
class ProviderControllerSecurityTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncProviderUseCase useCase;

    private ProviderDto echoedDto;

    @BeforeEach
    void setUp() {
        echoedDto = new ProviderDto(
                new ProviderIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        "R1", new BigDecimal("15.00"), false,
                        "Acme Proveedor S.L.", "Acme"),
                new ProviderCommercialDto(
                        ProviderType.PROVIDER, IsoStatus.NONE,
                        "Zoca", TransportType.PAID, "Servicio Normal", "EUR"),
                new ProviderPaymentMethodDto("Recibo 30 dias", null, null, null),
                new ProviderAddressDto(
                        "CL", "Rio", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new ProviderContactDto(
                        "+34", "981123456", null, null, null),
                null, null, true);
        when(useCase.execute(any())).thenReturn(new Result.Ok<>(echoedDto));
    }

    @Test
    void validTokenReturns200() throws Exception {
        String body = """
                {
                  "identification": {
                    "code": 1,
                    "country": {
                      "countryCode": "ES",
                      "name": "España"
                    },
                    "residenceType": "SPAIN",
                    "vatNumber": "12345678E",
                    "identificationType": "NIF_CIF_NIE",
                    "personType": "LEGAL",
                    "vatRegime": "R1",
                    "financialExpenseRate": 15.00,
                    "taxInvestment": false,
                    "legalName": "Acme Proveedor S.L.",
                    "tradeName": "Acme"
                  },
                  "commercial": {
                    "providerType": "PROVIDER",
                    "isoStatus": "NONE",
                    "agent": "Zoca",
                    "transportType": "PAID",
                    "shippingService": "Servicio Normal",
                    "currencyCode": "EUR"
                  },
                  "paymentMethod": {
                    "paymentMethod": "Recibo 30 dias",
                    "paymentDays": [15, 30],
                    "intervalDays": 30,
                    "numberOfPayments": 2
                  },
                  "billingAddress": {
                    "streetType": "CL",
                    "streetName": "Rio",
                    "streetNumber": "6",
                    "city": "A Coruna",
                    "postalCode": "15010",
                    "country": {
                      "countryCode": "ES",
                      "name": "España"
                    }
                  },
                  "contact": {
                    "phonePrefix": "+34",
                    "phoneNumber": "981123456",
                    "contactPersonFirstName": "Juan"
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
