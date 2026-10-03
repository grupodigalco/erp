package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerAddressDto;
import com.digalco.erp.customer.application.dto.CustomerCommercialDto;
import com.digalco.erp.customer.application.dto.CustomerContactDto;
import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.dto.CustomerIdentificationDto;
import com.digalco.erp.customer.application.dto.CustomerPaymentMethodDto;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Smoke test for {@code /api/customers/sync} + the shared bearer-token
 * security chain. Boots only what the controller needs — the security infra
 * from {@code shared} — without pulling the {@code app} module (avoids
 * the cyclic dependency {@code app → customer → app}).
 * <p>
 * The {@code SyncCustomerUseCase} bean is mocked so no JDBC code executes.
 */
@SpringBootTest(classes = CustomerTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
class CustomerControllerSecurityTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncCustomerUseCase useCase;

    private CustomerDto echoedDto;

    @BeforeEach
    void setUp() {
        echoedDto = new CustomerDto(
                new CustomerIdentificationDto(
                        1, new CountryDto("ES", "España"), ResidenceType.SPAIN, "12345678E",
                        IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                        null, null, false,
                        "Acme S.L.", "Acme", List.of("Empresa"),
                        null),
                new CustomerCommercialDto(
                        BillingType.DAILY,
                        null, null, null, TransportType.PAID, null,
                        com.digalco.erp.customer.domain.valueobjects.Currency.EUR),
                new CustomerPaymentMethodDto("Recibo 30 dias", List.of(15, 30), null, null),
                new CustomerAddressDto(
                        "CL", "Rio", "6", null, null,
                        "A Coruña", "15010", "A Coruña", new CountryDto("ES", "España")),
                new CustomerContactDto(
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
                    "taxInvestment": false,
                    "legalName": "Acme S.L.",
                    "tradeName": "Acme",
                    "activity": ["Empresa"],
                    "groupCode": null
                  },
                  "commercial": {
                    "billingType": "DAILY"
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
        mvc.perform(post("/api/customers/sync")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post("/api/customers/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void badTokenReturns401() throws Exception {
        mvc.perform(post("/api/customers/sync")
                        .header("Authorization", "Bearer wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}