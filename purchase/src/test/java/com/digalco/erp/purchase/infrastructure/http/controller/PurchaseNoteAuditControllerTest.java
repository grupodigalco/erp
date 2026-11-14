package com.digalco.erp.purchase.infrastructure.http.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.http.AuditBatchResultDto;
import com.digalco.erp.shared.application.audit.http.AuditDiscrepancyDto;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.audit.http.AuditUnexpectedNoteDto;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.InvalidValueException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.domain.valueobjects.identity.InvalidCodeException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.infrastructure.security.SecurityConfig;
import com.digalco.erp.shared.infrastructure.security.SwaggerUserDetailsService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

@WebMvcTest(PurchaseNoteAuditController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, PurchaseNoteAuditControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("PurchaseNoteAuditController.audit")
class PurchaseNoteAuditControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String DOCUMENT_KEY = "26/000100";

    private static final String VALID_BATCH_PAYLOAD = """
            {
              "from": "01-03-2026",
              "to": "31-03-2026",
              "notes": [
{
                  "exercise": 2026,
                  "series": "MAIN",
                  "number": 100,
                  "dates": {
                    "issueDate": "01-03-2026",
                    "deliveryDate": "05-03-2026",
                    "orderDate": "25-02-2026"
                  },
                  "references": {},
                  "provider": {"code": 42, "tradeName": "Proveedor Uno"},
                  "paymentMethod": {"paymentMethod": "C1"},
                  "taxConfiguration": {
                    "vatRegime": "R1",
                    "vatExemption": "NONE",
                    "vatRates": [{"vatType": "STANDARD", "percentage": 21.00}]
                  },
                  "totals": {
                    "taxableBase": 30.00,
                    "taxAmount": 6.30,
                    "withholdingAmount": 0.00,
                    "total": 36.30,
                    "breakdown": [
                      {"vatType": "STANDARD", "percentage": 21.00, "taxableBase": 30.00,
                       "taxAmount": 6.30, "totalAmount": 36.30}
                    ]
                  },
                  "observations": {},
                  "currency": {"currency": "EUR"},
                  "lines": [
                    {
                      "lineNumber": 1,
                      "sku": "ART-1",
                      "description": "Materia prima",
                      "weight": 1.500,
                      "quantity": 2.000,
                      "warrantyDays": -1,
                      "pricing": {
                        "unitCost": 10.00,
                        "unitPrice": 15.00,
                        "discount": {"kind": "NONE"}
                      },
                      "taxInfo": {"vatType": "STANDARD", "vatRate": 21.00}
                    }
                  ]
                }
              ]
            }
            """;

    private static final String VALID_PAYLOAD = """
{
                  "exercise": 2026,
                  "series": "MAIN",
                  "number": 100,
                  "dates": {
                    "issueDate": "01-03-2026",
                    "deliveryDate": "05-03-2026",
                    "orderDate": "25-02-2026"
                  },
                  "references": {},
                  "provider": {"code": 42, "tradeName": "Proveedor Uno"},
                  "paymentMethod": {"paymentMethod": "C1"},
                  "taxConfiguration": {
                    "vatRegime": "R1",
                    "vatExemption": "NONE",
                    "vatRates": [{"vatType": "STANDARD", "percentage": 21.00}]
                  },
                  "totals": {
                    "taxableBase": 30.00,
                    "taxAmount": 6.30,
                    "withholdingAmount": 0.00,
                    "total": 36.30,
                    "breakdown": [
                      {"vatType": "STANDARD", "percentage": 21.00, "taxableBase": 30.00,
                       "taxAmount": 6.30, "totalAmount": 36.30}
                    ]
                  },
                  "observations": {},
                  "currency": {"currency": "EUR"},
                  "lines": [
                    {
                      "lineNumber": 1,
                      "sku": "ART-1",
                      "description": "Materia prima",
                      "weight": 1.500,
                      "quantity": 2.000,
                      "warrantyDays": -1,
                      "pricing": {
                        "unitCost": 10.00,
                        "unitPrice": 15.00,
                        "discount": {"kind": "NONE"}
                      },
                      "taxInfo": {"vatType": "STANDARD", "vatRate": 21.00}
                    }
                  ]
                }
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuditPurchaseNoteUseCase useCase;

    @MockitoBean
    AuditPurchaseNoteBatchUseCase batchUseCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        PurchaseNoteAuditController purchaseNoteAuditController(AuditPurchaseNoteUseCase useCase,
                                                               AuditPurchaseNoteBatchUseCase batchUseCase) {
            return new PurchaseNoteAuditController(useCase, batchUseCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a consistent note returns 200 with an empty list of discrepancies")
        void consistentNote_returns200WithNoDiscrepancies() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new AuditResultDto(DOCUMENT_KEY, List.of()));

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.documentKey").value(DOCUMENT_KEY))
                    .andExpect(jsonPath("$.discrepancies").isEmpty());

            ArgumentCaptor<PurchaseNoteCommand> captor =
                    ArgumentCaptor.forClass(PurchaseNoteCommand.class);
            verify(useCase).execute(captor.capture());
            PurchaseNoteCommand command = captor.getValue();
            assertThat(command.exercise()).isEqualTo(2026);
            assertThat(command.series()).isEqualTo("MAIN");
            assertThat(command.number()).isEqualTo(100);
            assertThat(command.dates().issueDate()).isEqualTo(LocalDate.of(2026, 3, 1));
            assertThat(command.provider().code()).isEqualTo(42);
            assertThat(command.paymentMethod().paymentMethod()).isEqualTo("C1");
            assertThat(command.totals().taxableBase()).isEqualByComparingTo("30.00");
            assertThat(command.totals().taxAmount()).isEqualByComparingTo("6.30");
            assertThat(command.totals().total()).isEqualByComparingTo("36.30");
            assertThat(command.lines()).hasSize(1);
            assertThat(command.lines().get(0).lineNumber()).isEqualTo(1);
            assertThat(command.lines().get(0).sku()).isEqualTo("ART-1");
        }

        @Test
        @DisplayName("a note with discrepancies returns 200 with the list of discrepancies")
        void noteWithDiscrepancies_returns200WithTheDiscrepancies() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new AuditResultDto(DOCUMENT_KEY, List.of(new AuditDiscrepancyDto(
                            DOCUMENT_KEY,
                            AuditDiscrepancyScope.HEADER,
                            null,
                            AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                            "TOTAL_AMOUNT",
                            "36.300000",
                            "37.300000",
                            AuditDiscrepancySeverity.ERROR))));

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.documentKey").value(DOCUMENT_KEY))
                    .andExpect(jsonPath("$.discrepancies.length()").value(1))
                    .andExpect(jsonPath("$.discrepancies[0].scope").value("HEADER"))
                    .andExpect(jsonPath("$.discrepancies[0].code").value("HEADER_FIELD_MISMATCH"))
                    .andExpect(jsonPath("$.discrepancies[0].documentKey").value(DOCUMENT_KEY))
                    .andExpect(jsonPath("$.discrepancies[0].field").value("TOTAL_AMOUNT"))
                    .andExpect(jsonPath("$.discrepancies[0].expectedValue").value("36.300000"))
                    .andExpect(jsonPath("$.discrepancies[0].actualValue").value("37.300000"))
                    .andExpect(jsonPath("$.discrepancies[0].severity").value("ERROR"));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an invalid exercise returns 400 with {error,message}")
        void invalidExercise_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new InvalidExerciseException(123, "must have 2 or 4 digits"));

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("123")));
        }

        @Test
        @DisplayName("a malformed value of the payload returns 400 with {error,message}")
        void malformedValue_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new InvalidPurchaseNoteValueException("taxableBase", null,
                            "must not be null"));

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("taxableBase")));
        }

        @Test
        @DisplayName("a malformed code returns 400 with {error,message}")
        void malformedCode_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new InvalidCodeException(0));

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid code value")));
        }

        @Test
        @DisplayName("an unexpected domain error returns 422 with {error,message}")
        void unexpectedDomainError_returns422WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new DomainException("boom") {
                    });

            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("boom")));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/purchase-notes/audit")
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
            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"exercise\": 2026,"))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(PurchaseNoteCommand.class));
        }

        @Test
        @DisplayName("a missing mandatory field returns 400 and never invokes the use case")
        void missingMandatoryField_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/audit")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"series\": \"MAIN\",", "")))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(PurchaseNoteCommand.class));
        }
    }

    @Nested
    @DisplayName("security")
    class Security {

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/purchase-notes/audit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("batch endpoint")
    class BatchEndpoint {

        @Test
        @DisplayName("a batch returns 200 with the aggregated report")
        void batch_returns200WithTheAggregatedReport() throws Exception {
            when(batchUseCase.execute(any(AuditPurchaseNoteBatchCommand.class)))
                    .thenReturn(new AuditBatchResultDto(
                            LocalDate.of(2026, 3, 1),
                            LocalDate.of(2026, 3, 31),
                            List.of(new AuditResultDto(DOCUMENT_KEY, List.of(new AuditDiscrepancyDto(
                                    DOCUMENT_KEY,
                                    AuditDiscrepancyScope.HEADER,
                                    null,
                                    AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                                    "TOTAL_AMOUNT",
                                    "36.300000",
                                    "37.300000",
                                    AuditDiscrepancySeverity.ERROR)))),
                            List.of(AuditUnexpectedNoteDto.unexpectedInErp("26/000200"))));

            mvc.perform(post("/api/purchase-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BATCH_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.from").value("01-03-2026"))
                    .andExpect(jsonPath("$.to").value("31-03-2026"))
                    .andExpect(jsonPath("$.results.length()").value(1))
                    .andExpect(jsonPath("$.results[0].documentKey").value(DOCUMENT_KEY))
                    .andExpect(jsonPath("$.results[0].discrepancies[0].code").value("HEADER_FIELD_MISMATCH"))
                    .andExpect(jsonPath("$.results[0].discrepancies[0].documentKey").value(DOCUMENT_KEY))
                    .andExpect(jsonPath("$.unexpectedInErp.length()").value(1))
                    .andExpect(jsonPath("$.unexpectedInErp[0].type").value("NOTE_UNEXPECTED_IN_ERP"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].documentKey").value("26/000200"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].severity").value("WARNING"))
                    .andExpect(jsonPath("$.unexpectedInErp[0].CAN").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].EJEALB").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].NUMALB").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].FECALB").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].CODPRO").doesNotExist())
                    .andExpect(jsonPath("$.unexpectedInErp[0].TOTFAC").doesNotExist());

            ArgumentCaptor<AuditPurchaseNoteBatchCommand> captor =
                    ArgumentCaptor.forClass(AuditPurchaseNoteBatchCommand.class);
            verify(batchUseCase).execute(captor.capture());
            AuditPurchaseNoteBatchCommand command = captor.getValue();
            assertThat(command.from()).isEqualTo(LocalDate.of(2026, 3, 1));
            assertThat(command.to()).isEqualTo(LocalDate.of(2026, 3, 31));
            assertThat(command.notes()).hasSize(1);
            assertThat(command.notes().get(0).number()).isEqualTo(100);
        }

        @Test
        @DisplayName("an inverted range returns 400 with {error,message}")
        void invertedRange_returns400WithValidation() throws Exception {
            when(batchUseCase.execute(any(AuditPurchaseNoteBatchCommand.class)))
                    .thenThrow(new InvalidValueException("auditBatch.to", "2026-03-31",
                            "must not be earlier than 'from' '2026-03-01'"));

            mvc.perform(post("/api/purchase-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BATCH_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("auditBatch.to")));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(batchUseCase.execute(any(AuditPurchaseNoteBatchCommand.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/purchase-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BATCH_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }

        @Test
        @DisplayName("malformed JSON returns 400 and never invokes the use case")
        void malformedJson_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/audit/batch")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"from\": \"01-03-2026\","))
                    .andExpect(status().isBadRequest());

            verify(batchUseCase, never()).execute(any(AuditPurchaseNoteBatchCommand.class));
        }

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(post("/api/purchase-notes/audit/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_BATCH_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }
    }
}
