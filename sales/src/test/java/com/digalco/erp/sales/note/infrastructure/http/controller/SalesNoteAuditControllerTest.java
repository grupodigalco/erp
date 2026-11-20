package com.digalco.erp.sales.note.infrastructure.http.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditBatchRequestDto;
import com.digalco.erp.shared.application.audit.http.AuditBatchResultDto;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.audit.http.AuditDiscrepancyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.shared.application.audit.http.AuditUnexpectedNoteDto;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteBatchUseCase;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePostalCodeNotFoundException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.infrastructure.security.SecurityConfig;
import com.digalco.erp.shared.infrastructure.security.SwaggerUserDetailsService;
import java.time.LocalDate;
import java.util.List;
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

@WebMvcTest(SalesNoteAuditController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, SalesNoteAuditControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("SalesNoteAuditController")
class SalesNoteAuditControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String NOTE_PAYLOAD = """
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

    private static final String BATCH_PAYLOAD = """
            {
              "from": "01-01-2026",
              "to": "31-01-2026",
              "notes": [
            %s
              ]
            }
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuditSalesNoteUseCase useCase;

    @MockitoBean
    AuditSalesNoteBatchUseCase batchUseCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        SalesNoteAuditController salesNoteAuditController(AuditSalesNoteUseCase useCase,
                                                           AuditSalesNoteBatchUseCase batchUseCase) {
            return new SalesNoteAuditController(useCase, batchUseCase);
        }
    }

    @Nested
    @DisplayName("audit of a single note")
    class SingleNote {

        @Test
        @DisplayName("a note without discrepancies returns 200 with the report")
        void noteWithoutDiscrepancies_returns200WithTheReport() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenReturn(new AuditResultDto("26/000042", List.of()));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.documentKey").value("26/000042"))
                    .andExpect(jsonPath("$.discrepancies").isEmpty());
        }

        @Test
        @DisplayName("a note with discrepancies returns 200 with the report")
        void noteWithDiscrepancies_returns200WithTheReport() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenReturn(new AuditResultDto("26/000042", List.of(
                            new AuditDiscrepancyDto("26/000042", AuditDiscrepancyScope.HEADER, null,
                                    AuditDiscrepancyCode.HEADER_FIELD_MISMATCH, "CUSTOMER_CODE", "00001", "00002",
                                    AuditDiscrepancySeverity.ERROR))));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.discrepancies[0].code").value("HEADER_FIELD_MISMATCH"))
                    .andExpect(jsonPath("$.discrepancies[0].field").value("CUSTOMER_CODE"))
                    .andExpect(jsonPath("$.discrepancies[0].expectedValue").value("00001"))
                    .andExpect(jsonPath("$.discrepancies[0].actualValue").value("00002"))
                    .andExpect(jsonPath("$.discrepancies[0].severity").value("ERROR"));
        }

        @Test
        @DisplayName("an invalid payload returns 400 and never invokes the use case")
        void invalidPayload_returns400WithoutInvokingTheUseCase() throws Exception {
            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD.replace("\"currency\": {", "\"currencyRemoved\": {")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(SalesNoteDto.class));
        }

        @Test
        @DisplayName("an invalid exercise returns 400 with error validation")
        void invalidExercise_returns400WithValidation() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new InvalidSalesNoteValueException("exercise", "0", "unknown exercise"));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("exercise")));
        }

        @Test
        @DisplayName("an unknown payment method returns 422 with error payment_method_not_found")
        void unknownPaymentMethod_returns422WithPaymentMethodNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNotePaymentMethodNotFoundException("Transfer"));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("payment_method_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("Transfer")));
        }

        @Test
        @DisplayName("an unknown delivery postal code returns 422 with error postal_code_not_found")
        void unknownDeliveryPostalCode_returns422WithPostalCodeNotFound() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new SalesNotePostalCodeNotFoundException("1501", "ES"));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("postal_code_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("1501")));
        }

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/sales-notes/audit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(SalesNoteDto.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/sales-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(NOTE_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }
    }

    @Nested
    @DisplayName("audit of a batch of notes")
    class Batch {

        @Test
        @DisplayName("a batch without discrepancies returns 200 with the report")
        void batchWithoutDiscrepancies_returns200WithTheReport() throws Exception {
            when(batchUseCase.execute(any(SalesNoteAuditBatchRequestDto.class)))
                    .thenReturn(new AuditBatchResultDto(
                            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                            List.of(new AuditResultDto("26/000042", List.of())),
                            List.of()));

            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.from").value("01-01-2026"))
                    .andExpect(jsonPath("$.to").value("31-01-2026"))
                    .andExpect(jsonPath("$.results[0].documentKey").value("26/000042"))
                    .andExpect(jsonPath("$.unexpectedInErp").isEmpty());
        }

        @Test
        @DisplayName("a batch with discrepancies returns 200 with the report")
        void batchWithDiscrepancies_returns200WithTheReport() throws Exception {
            when(batchUseCase.execute(any(SalesNoteAuditBatchRequestDto.class)))
                    .thenReturn(new AuditBatchResultDto(
                            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                            List.of(new AuditResultDto("26/000042", List.of(
                                    new AuditDiscrepancyDto("26/000042", AuditDiscrepancyScope.HEADER, null,
                                            AuditDiscrepancyCode.NOTE_MISSING_IN_ERP, null, null, null,
                                            AuditDiscrepancySeverity.ERROR)))),
                            List.of(new AuditUnexpectedNoteDto(AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                                    "26/000099", AuditDiscrepancySeverity.WARNING))));

            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.results[0].discrepancies[0].code").value("NOTE_MISSING_IN_ERP"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].type").value("NOTE_UNEXPECTED_IN_ERP"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].documentKey").value("26/000099"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].severity").value("WARNING"));
        }

        @Test
        @DisplayName("the unexpected notes publish only the informative fields and no nulls")
        void batchUnexpectedNotes_publishOnlyTheInformativeFieldsAndNoNulls() throws Exception {
            when(batchUseCase.execute(any(SalesNoteAuditBatchRequestDto.class)))
                    .thenReturn(new AuditBatchResultDto(
                            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                            List.of(),
                            List.of(new AuditUnexpectedNoteDto(AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                                    "26/000099", AuditDiscrepancySeverity.WARNING))));

            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unexpectedInErp[0].type").value("NOTE_UNEXPECTED_IN_ERP"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].documentKey").value("26/000099"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].severity").value("WARNING"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].code").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].scope").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].lineNumber").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].field").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].expectedValue").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].actualValue").doesNotExist());
        }

        @Test
        @DisplayName("an invalid payload returns 400 and never invokes the use case")
        void invalidPayload_returns400WithoutInvokingTheUseCase() throws Exception {
            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(BATCH_PAYLOAD.formatted(NOTE_PAYLOAD).replace("\"from\":", "\"fromRemoved\":")))
                    .andExpect(status().isBadRequest());

            verify(batchUseCase, never()).execute(any(SalesNoteAuditBatchRequestDto.class));
        }

        @Test
        @DisplayName("an inverted date range returns 400 with error validation")
        void invertedDateRange_returns400WithValidation() throws Exception {
            when(batchUseCase.execute(any(SalesNoteAuditBatchRequestDto.class)))
                    .thenThrow(new InvalidSalesNoteValueException("to", "01-01-2026", "must not be before 'from'"));

            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("to")));
        }

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/sales-notes/audit/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(batchUseCase.execute(any(SalesNoteAuditBatchRequestDto.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/sales-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(batchPayload()))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }
    }

    private static String batchPayload() {
        return BATCH_PAYLOAD.formatted(NOTE_PAYLOAD);
    }
}
