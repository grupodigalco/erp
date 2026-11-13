package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteDeleteError;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseNoteDeleteController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, PurchaseNoteDeleteControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("PurchaseNoteDeleteController.delete")
class PurchaseNoteDeleteControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DeletePurchaseNoteUseCase useCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        PurchaseNoteDeleteController purchaseNoteDeleteController(DeletePurchaseNoteUseCase useCase) {
            return new PurchaseNoteDeleteController(useCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a deleted note returns 204 with an empty body")
        void deletedNote_returns204WithAnEmptyBody() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenReturn(new Result.Ok<>(null));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent())
                    .andExpect(jsonPath("$").doesNotExist());

            ArgumentCaptor<DeletePurchaseNoteCommand> captor =
                    ArgumentCaptor.forClass(DeletePurchaseNoteCommand.class);
            verify(useCase).execute(captor.capture());
            DeletePurchaseNoteCommand command = captor.getValue();
            assertThat(command.exercise().value()).isEqualTo(2026);
            assertThat(command.number().value()).isEqualTo(42);
        }

        @Test
        @DisplayName("an exercise written with four digits reaches the use case as it was written")
        void fourDigitExercise_reachesTheUseCaseAsItWasWritten() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenReturn(new Result.Ok<>(null));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<DeletePurchaseNoteCommand> captor =
                    ArgumentCaptor.forClass(DeletePurchaseNoteCommand.class);
            verify(useCase).execute(captor.capture());
            assertThat(captor.getValue().exercise().value()).isEqualTo(2026);
        }

        @Test
        @DisplayName("an exercise written with two digits reaches the use case as it was written")
        void twoDigitExercise_reachesTheUseCaseAsItWasWritten() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenReturn(new Result.Ok<>(null));

            mvc.perform(delete("/api/purchase-notes/26/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<DeletePurchaseNoteCommand> captor =
                    ArgumentCaptor.forClass(DeletePurchaseNoteCommand.class);
            verify(useCase).execute(captor.capture());
            assertThat(captor.getValue().exercise().value()).isEqualTo(26);
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an unknown note returns 404 with {error,message}")
        void unknownNote_returns404() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(
                            new PurchaseNoteDeleteError.NotFound(PurchaseNoteId.create(2026, 42))));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("2026/42")));
        }

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenReturn(new Result.Error<>(
                            new PurchaseNoteDeleteError.AlreadyInvoiced(PurchaseNoteId.create(2026, 42))));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("an already invoiced exception thrown by the adapter returns 409 with error already_invoiced")
        void alreadyInvoicedException_returns409() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenThrow(new PurchaseNoteAlreadyInvoicedException(
                            Exercise.create(2026), PurchaseNoteNumber.create(42)));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("an exercise written with three digits returns 400 with error validation and never invokes the use case")
        void malformedExercise_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(delete("/api/purchase-notes/123/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));

            verify(useCase, never()).execute(any(DeletePurchaseNoteCommand.class));
        }

        @Test
        @DisplayName("a note number of zero returns 400 with error validation and never invokes the use case")
        void zeroNoteNumber_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(delete("/api/purchase-notes/2026/0")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));

            verify(useCase, never()).execute(any(DeletePurchaseNoteCommand.class));
        }

        @Test
        @DisplayName("an unexpected domain error returns 422 with error validation")
        void unexpectedDomainError_returns422() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenThrow(new DomainException("boom") {
                    });

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("boom")));
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            when(useCase.execute(any(DeletePurchaseNoteCommand.class)))
                    .thenThrow(new TechnicalFailureException("connectivity: db down"));

            mvc.perform(delete("/api/purchase-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error").value("technical_error"))
                    .andExpect(jsonPath("$.message").value(containsString("connectivity")));
        }
    }

    @Nested
    @DisplayName("security")
    class Security {

        @Test
        @DisplayName("a request without a Bearer token returns 401")
        void missingToken_returns401() throws Exception {
            mvc.perform(delete("/api/purchase-notes/2026/42"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
