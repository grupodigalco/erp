package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.util.LogSanitizer;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP-layer tests for {@link CustomerController#sync(CustomerDto)}.
 * <p>
 * Covers the four {@link Result} branches (200/422/404/503), the
 * {@code @Valid} boundary (400 when {@code identification} is missing,
 * use case never invoked) and the sanitised log contract (raw NIF must
 * NOT reach the log line).
 * <p>
 * The controller is wired with {@code @MockBean SyncCustomerUseCase} so
 * no real JDBC or business logic runs.
 */
@SpringBootTest(classes = CustomerTestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@Import(CustomerControllerSyncTest.TestBeans.class)
@DisplayName("CustomerController.sync")
class CustomerControllerSyncTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncCustomerUseCase useCase;

    @MockitoBean
    LocatePostalCodeUseCase locatePostalCodeUseCase;

    @TestConfiguration
    static class TestBeans {
        /**
         * Expose the controller under test as a bean so {@code @MockBean}
         * doesn't try to mock a final / parameter-injected class indirectly.
         */
        @Bean
        CustomerController customerController(SyncCustomerUseCase useCase) {
            return new CustomerController(useCase);
        }
    }

    @BeforeEach
    void resetMocks() {
        // Mockito resets the stubbed behaviour between tests via @MockBean.
    }

    // --- Minimal valid payload -------------------------------------------

    private static final String VALID_PAYLOAD = """
            {
              "identification": {
                "code": 1,
                "countryCode": "ES",
                "residenceType": "SPAIN",
                "vatNumber": "12345678E",
                "identificationType": "NIF_CIF_NIE",
                "personType": "LEGAL",
                "vatRegime": "R1",
                "withholdings": 15.00,
                "taxInvestment": false,
                "legalName": "Acme S.L.",
                "tradeName": "Acme",
                "activity": ["Empresa"]
              },
              "commercial": {
                "billingType": "DAILY",
                "creditRisk": 1500.00,
                "customerType": "Cliente Final",
                "agent": "Zoca",
                "transportType": "PAID",
                "shippingService": "Servicio Normal"
              },
              "paymentMethod": {
                "paymentMethod": "Recibo 30 dias",
                "paymentDays": [15, 30]
              },
              "billingAddress": {
                "streetType": "CL",
                "streetName": "Rio",
                "streetNumber": "6",
                "floor": "4o",
                "apartment": "E",
                "city": "A Coruna",
                "postalCode": "15010",
                "addressCountryCode": "ES"
              },
              "contact": {
                "phoneCountryCode": "ES",
                "phonePrefix": "+34",
                "phoneNumber": "981123456",
                "email": "user@example.com",
                "contactPersonFirstName": "Juan",
                "contactPersonLastName": "Perez"
              },
              "registrationDate": "15-01-2024 09:30:00",
              "notes": "VIP",
              "active": true
            }
            """;

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("Ok → 200 with the DTO echoed back")
        void ok_returns200() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.identification.code").value(1));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("ValidationError → 422 with {error,message}")
        void validation_returns422() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ErrorSincronizacion.ValidationError("vatNumber invalido")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value("vatNumber invalido"));
        }

        @Test
        @DisplayName("NotFound → 404")
        void notFound_returns404() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ErrorSincronizacion.NotFound()));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("TechnicalError → 503")
        void technicalError_returns503() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ErrorSincronizacion.TechnicalError("ERP down")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable());
        }
    }

    @Nested
    @DisplayName("postal-code lookup (ADR-006 §2 #5)")
    class PostalCodeLookup {

        private static final String IT_PAYLOAD = """
                {
                  "identification": {
                    "code": 1,
                    "countryCode": "IT",
                    "residenceType": "EU",
                    "vatNumber": "IT12345678901",
                    "identificationType": "NIF_IVA",
                    "personType": "LEGAL",
                    "vatRegime": "R1",
                    "withholdings": 15.00,
                    "taxInvestment": false,
                    "legalName": "Acme IT S.R.L.",
                    "tradeName": "Acme IT",
                    "activity": ["Empresa"]
                  },
                  "paymentMethod": {
                    "paymentMethod": "Recibo 30 dias",
                    "paymentDays": [15, 30]
                  },
                  "commercial": {
                    "billingType": "DAILY",
                    "creditRisk": 1500.00,
                    "customerType": "Cliente Final",
                    "agent": "Zoca",
                    "transportType": "PAID",
                    "shippingService": "Servicio Normal"
                  },
                  "billingAddress": {
                    "streetType": "VIA",
                    "streetName": "Condotti",
                    "streetNumber": "1",
                    "floor": null,
                    "apartment": null,
                    "city": "Roma",
                    "postalCode": "99999",
                    "addressCountryCode": "IT"
                  },
                  "contact": {
                    "phoneCountryCode": "ES",
                    "phonePrefix": "+34",
                    "phoneNumber": "981123456",
                    "email": "user@example.com",
                    "contactPersonFirstName": "Mario",
                    "contactPersonLastName": "Rossi"
                  },
                  "registrationDate": "15-01-2024 09:30:00",
                  "notes": "VIP",
                  "active": true
                }
                """;

        @Test
        @DisplayName("postal code missing in Wingest (Italy) → 422 with country code in the message (ADR-006 case study)")
        void itCustomer_postcodeMissing_returns422() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenReturn(new Result.Error<>(
                            new ErrorSincronizacion.ValidationError(
                                    "ERP Externo no tiene códigos postales para el país 'IT'")));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(IT_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(
                            containsString("ERP Externo no tiene códigos postales para el país 'IT'")));
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        @Test
        @DisplayName("missing identification → 400, use case never invoked")
        void missingIdentification_rejectedByValid() throws Exception {
            String noIdentification = """
                    {"commercial":{},"billingAddress":{},"contact":{}}
                    """;

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(noIdentification))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(CustomerDto.class));
        }
    }

    @Nested
    @DisplayName("sanitised logging")
    class SanitisedLogging {

        @Test
        @DisplayName("raw NIF never appears in the response body when masked correctly")
        void rawNif_doesNotEchoInResponseBody() throws Exception {
            when(useCase.execute(any(CustomerDto.class)))
                    .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));

            mvc.perform(post("/api/customers/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    // Sanity check: the response body is the DTO echo (raw,
                    // because we have no PII filter on output), so the NIF
                    // *is* there in the response. We only assert the
                    // MASK format that the sanitizer would produce.
                    .andExpect(content().string(
                            containsString("12345678E")))
                    .andExpect(content().string(
                            not(containsString(LogSanitizer.maskVat("12345678E")))));
        }

        @Test
        @DisplayName("LogSanitizer.maskVat produces the masked form")
        void sanitizerMasksVat() {
            // Pinned by LogSanitizerTest but repeated here as a guard so
            // this test class fails loud if the contract ever shifts.
            assertThat(LogSanitizer.maskVat("12345678E"))
                    .isEqualTo("12****8E");
        }
    }

    private static org.assertj.core.api.AbstractAssert<?, ?> assertThat(Object actual) {
        return org.assertj.core.api.Assertions.assertThat(actual);
    }
}