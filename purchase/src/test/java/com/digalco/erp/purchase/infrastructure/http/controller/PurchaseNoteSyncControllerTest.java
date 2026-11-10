package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.error.PaymentMethodCodeTooLongException;
import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.InvalidCodeException;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.infrastructure.security.SecurityConfig;
import com.digalco.erp.shared.infrastructure.security.SwaggerUserDetailsService;
import com.digalco.erp.shared.result.Result;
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

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseNoteSyncController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, PurchaseNoteSyncControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("PurchaseNoteSyncController.sync")
class PurchaseNoteSyncControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    private static final String VALID_PAYLOAD = """
            {
              "exercise": 2026,
              "number": 42,
              "issueDate": "01-03-2026",
              "providerCode": 42,
              "paymentMethodCode": "C1",
              "taxableBase": 30.00,
              "vatAmount": 6.30,
              "totalAmount": 36.30,
              "lines": [
                {
                  "lineNumber": 1,
                  "productCode": "ART-1",
                  "quantity": 2.000000,
                  "unitPrice": 15.00,
                  "subtotal": 10.00,
                  "description": "raw material"
                },
                {
                  "lineNumber": 2,
                  "productCode": "ART-2",
                  "quantity": 1.000000,
                  "unitPrice": 20.00,
                  "subtotal": 20.00
                }
              ]
            }
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SyncPurchaseNoteUseCase useCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        PurchaseNoteSyncController purchaseNoteSyncController(SyncPurchaseNoteUseCase useCase) {
            return new PurchaseNoteSyncController(useCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a valid purchase note returns 200 with the synchronized note identity")
        void validPurchaseNote_returns200WithTheSynchronizedIdentity() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Ok<>(PurchaseNoteId.create(2026, 42)));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.exercise").value(2026))
                    .andExpect(jsonPath("$.number").value(42));

            ArgumentCaptor<PurchaseNoteCommand> captor = ArgumentCaptor.forClass(PurchaseNoteCommand.class);
            verify(useCase).execute(captor.capture());
            PurchaseNoteCommand command = captor.getValue();
            assertThat(command.exercise()).isEqualTo(2026);
            assertThat(command.noteNumber()).isEqualTo(42);
            assertThat(command.providerCode()).isEqualTo(42);
            assertThat(command.paymentMethodCode()).isEqualTo("C1");
            assertThat(command.issueDate()).isEqualTo(LocalDate.of(2026, 3, 1));
            assertThat(command.taxableBase()).isEqualByComparingTo("30.00");
            assertThat(command.vatAmount()).isEqualByComparingTo("6.30");
            assertThat(command.totalAmount()).isEqualByComparingTo("36.30");
            assertThat(command.lines()).hasSize(2);
            assertThat(command.lines().get(0).lineNumber()).isEqualTo(1);
            assertThat(command.lines().get(0).productCode()).isEqualTo("ART-1");
            assertThat(command.lines().get(1).lineNumber()).isEqualTo(2);
            assertThat(command.lines().get(1).productCode()).isEqualTo("ART-2");
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(
                            new PurchaseNoteSyncError.AlreadyInvoiced(PurchaseNoteId.create(2026, 42))));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("a payment method code longer than the ERP capacity returns 422 with error validation")
        void anOversizedPaymentMethodCode_returns422WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new PaymentMethodCodeTooLongException(2, 3));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("2")))
                    .andExpect(jsonPath("$.message").value(containsString("3")));
        }

        @Test
        @DisplayName("an unknown provider returns 422 with error provider_not_found")
        void unknownProvider_returns422WithProviderNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(
                            new PurchaseNoteSyncError.ProviderNotFound(Code.create(42))));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("provider_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("42")));
        }

        @Test
        @DisplayName("an unknown payment method returns 422 with error payment_method_not_found")
        void unknownPaymentMethod_returns422WithPaymentMethodNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(
                            new PurchaseNoteSyncError.PaymentMethodNotFound(PaymentMethodCode.create("C1"))));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("payment_method_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("C1")));
        }

        @Test
        @DisplayName("an unknown product returns 422 with error product_not_found")
        void unknownProduct_returns422WithProductNotFound() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(new PurchaseNoteSyncError.ProductNotFound("ART-2")));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("product_not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("ART-2")));
        }

        @Test
        @DisplayName("a broken domain invariant returns 422 with error validation")
        void brokenDomainInvariant_returns422WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(new PurchaseNoteSyncError.DomainValidationError(
                            "purchase note taxable base 99.00 does not match the sum of its lines 30.00")));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("99.00")));
        }

        @Test
        @DisplayName("an already invoiced exception thrown by the use case returns 409 with error already_invoiced")
        void alreadyInvoicedException_returns409() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new PurchaseNoteAlreadyInvoicedException(
                            Exercise.create(2026), PurchaseNoteNumber.create(42)));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("a malformed code thrown by the use case returns 400 with error validation")
        void malformedCode_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new InvalidCodeException(0));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("Invalid code value")));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }

        @Test
        @DisplayName("an exercise with three digits returns 400 with error validation")
        void malformedExercise_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(new PurchaseNoteSyncError.MalformedPayload(
                            "Invalid exercise '123': must have 2 or 4 digits")));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"exercise\": 2026,", "\"exercise\": 123,")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("123")));
        }

        @Test
        @DisplayName("a note number that is not greater than zero returns 400 with error validation")
        void nonPositiveNoteNumber_returns400WithValidation() throws Exception {
            when(useCase.execute(any(PurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(new PurchaseNoteSyncError.MalformedPayload(
                            "purchase note number must be greater than 0")));

            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"number\": 42,", "\"number\": 0,")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value("purchase note number must be greater than 0"));
        }
    }

    @Nested
    @DisplayName("validation boundary")
    class ValidationBoundary {

        @Test
        @DisplayName("malformed JSON returns 400 and never invokes the use case")
        void malformedJson_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"exercise\": 2026,"))
                    .andExpect(status().isBadRequest());

            verify(useCase, never()).execute(any(PurchaseNoteCommand.class));
        }

        @Test
        @DisplayName("a missing mandatory field returns 400 and never invokes the use case")
        void missingMandatoryField_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(post("/api/purchase-notes/sync")
                            .header("Authorization", "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD.replace("\"providerCode\": 42,", "")))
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
            mvc.perform(post("/api/purchase-notes/sync")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(VALID_PAYLOAD))
                    .andExpect(status().isUnauthorized());
        }
    }
}
