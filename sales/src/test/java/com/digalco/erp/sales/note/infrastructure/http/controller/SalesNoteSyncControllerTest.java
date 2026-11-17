package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteCustomerNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePostalCodeNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentDaysExceededException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteProductNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.infrastructure.security.SecurityConfig;
import com.digalco.erp.shared.infrastructure.security.SwaggerUserDetailsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SalesNoteSyncController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, SalesNoteSyncControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("SalesNoteSyncController.sync")
class SalesNoteSyncControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String VALID_PAYLOAD = """
            {
              "exercise": 2026,
              "series": "MAIN",
              "number": 42,
              "dates": {
                "orderDate": "10-01-2026"
              },
              "references": {},
              "customer": {
                "code": 1001,
                "tradeName": "Cliente Uno S.L."
              },
              "taxConfiguration": {
                "vatRegime": "R1",
                "vatExemption": "NONE",
                "vatRates": []
              },
              "totals": {
                "taxableBase": 1000.00,
                "taxAmount": 210.00,
                "withholdingAmount": 0.00,
                "total": 1210.00,
                "breakdown": []
              },
              "observations": {},
              "currency": {
                "currency": "EUR"
              }
            }
            """;

    // The note the use case returns: the state that the external ERP really holds.
    private static final SalesNoteDto PERSISTED_NOTE = new SalesNoteDto(
            2026,
            "MAIN",
            42,
            new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
            new SalesNoteReferencesDto(null, null, null),
            new SalesNoteCustomerDto(1001, null),
            null,
            null,
            null,
            new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
            new SalesNoteTotalsDto(new BigDecimal("1000.00"), new BigDecimal("210.00"),
                    new BigDecimal("0.00"), new BigDecimal("1210.00"), List.of()),
            null,
            new SalesNoteObservationsDto(null, null),
            new SalesNoteCurrencyDto("EUR", null),
            List.of(new SalesNoteLineDto(
                    new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                    "SKU-0001",
                    "Producto A",
                    new BigDecimal("1.500"),
                    null,
                    new BigDecimal("2.000"),
                    new SalesNoteWarrantyDto("NONE", 0),
                    new SalesNoteLinePricingDto(new BigDecimal("10.00"), new BigDecimal("20.00"), null),
                    new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                    List.of(),
                    List.of())));

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncSalesNoteUseCase useCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        SalesNoteSyncController salesNoteSyncController(SyncSalesNoteUseCase useCase) {
            return new SalesNoteSyncController(useCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a created note returns 200 with the synchronized note")
        void createdNote_returns200WithTheSynchronizedNote() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class))).thenReturn(PERSISTED_NOTE);

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exercise").value(2026))
                    .andExpect(jsonPath("$.series").value("MAIN"))
                    .andExpect(jsonPath("$.number").value(42))
                    .andExpect(jsonPath("$.customer.code").value(1001))
                    .andExpect(jsonPath("$.lines[0].sku").value("SKU-0001"))
                    .andExpect(jsonPath("$.totals.total").value(1210.00))
                    .andExpect(jsonPath("$.currency.currency").value("EUR"));
        }

        @Test
        @DisplayName("an updated note returns 200 with the synchronized note")
        void updatedNote_returns200WithTheSynchronizedNote() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class))).thenReturn(PERSISTED_NOTE);

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.number").value(42))
                    .andExpect(jsonPath("$.customer.code").value(1001));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNoteAlreadyInvoicedException(SalesNoteId.create(2026, 42)));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("an unknown customer returns 422 with error customer_not_found")
        void unknownCustomer_returns422WithCustomerNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNoteCustomerNotFoundException(1001));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("customer_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("1001")));
        }

        @Test
        @DisplayName("an unknown payment method returns 422 with error payment_method_not_found")
        void unknownPaymentMethod_returns422WithPaymentMethodNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNotePaymentMethodNotFoundException("Transfer"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("payment_method_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("Transfer")));
        }

        @Test
        @DisplayName("an unknown delivery postal code returns 422 with error postal_code_not_found")
        void unknownPostalCode_returns422WithPostalCodeNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNotePostalCodeNotFoundException("15010", "ES"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("postal_code_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("15010")));
        }

        @Test
        @DisplayName("an unknown product returns 422 with error product_not_found")
        void unknownProduct_returns422WithProductNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNoteProductNotFoundException(List.of("INEXISTENTE_999")));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("product_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("INEXISTENTE_999")));
        }

        @Test
        @DisplayName("an invalid field value returns 400 naming the field")
        void invalidValue_returns400NamingTheField() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidSalesNoteValueException("series", "UNKNOWN", "unknown series"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("series")));
        }

        @Test
        @DisplayName("an invalid sales note returns 400 with {error,message}")
        void invalidSalesNote_returns400() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidSalesNoteException("customer"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));
        }

        @Test
        @DisplayName("an exercise with three digits returns 400 with error validation")
        void malformedExercise_returns400WithValidation() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidExerciseException(123, "must have 2 or 4 digits"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"exercise\": 2026,", "\"exercise\": 123,")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("123")));
        }

        @Test
        @DisplayName("too many payment days return 422 naming the day count")
        void paymentDaysExceeded_returns422NamingTheDayCount() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNotePaymentDaysExceededException(3, 2));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("3")));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        @Test
        @DisplayName("malformed JSON returns 400 and never invokes the use case")
        void malformedJson_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"exercise\": 2026,"))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(SalesNoteDto.class));
        }

        @Test
        @DisplayName("a missing mandatory field returns 400 and never invokes the use case")
        void missingMandatoryField_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"customer\": {", "\"customerRemoved\": {")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(SalesNoteDto.class));
        }
    }

    @Nested
    @DisplayName("security")
    class Security {

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/sales-notes/sync")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }
    }
}
