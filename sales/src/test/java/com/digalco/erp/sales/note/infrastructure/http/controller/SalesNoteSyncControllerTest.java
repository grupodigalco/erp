package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteCustomerNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentDaysExceededException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteProductNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteSyncResult;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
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

import java.time.Instant;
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
@Import({SecurityConfig.class, SwaggerUserDetailsService.class, SalesNoteSyncControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("SalesNoteSyncController.sync")
class SalesNoteSyncControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String VALID_PAYLOAD = """
            {
              "exercise": 2026,
              "series": 1,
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
        @DisplayName("a created note returns 200 with the sync result")
        void createdNote_returns200WithSyncResult() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenReturn(new SalesNoteSyncResult(2026, 1, 42, Instant.parse("2026-01-10T10:15:30Z"),
                            SalesNoteSyncResult.Action.CREATED));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exercise").value(2026))
                    .andExpect(jsonPath("$.series").value(1))
                    .andExpect(jsonPath("$.number").value(42))
                    .andExpect(jsonPath("$.timestamp").value("2026-01-10T10:15:30Z"))
                    .andExpect(jsonPath("$.action").value("CREATED"));
        }

        @Test
        @DisplayName("an updated note returns 200 with action UPDATED")
        void updatedNote_returns200WithUpdatedAction() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenReturn(new SalesNoteSyncResult(2026, 1, 42, Instant.parse("2026-01-10T10:15:30Z"),
                            SalesNoteSyncResult.Action.UPDATED));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.action").value("UPDATED"));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNoteAlreadyInvoicedException(2026, 1, 42));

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
        @DisplayName("an invalid field value returns 422 naming the field")
        void invalidValue_returns422NamingTheField() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidSalesNoteValueException("series", "9", "unknown series"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("series")));
        }

        @Test
        @DisplayName("an invalid sales note returns 422 with {error,message}")
        void invalidSalesNote_returns422() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidSalesNoteException("customer"));

            mvc.perform(post("/api/sales-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"));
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
