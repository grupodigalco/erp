package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteNotFoundException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SalesNoteDeleteController.class)
@AutoConfigureMockMvc
@Import({SecurityConfig.class, SwaggerUserDetailsService.class,
        GlobalExceptionHandler.class, SalesNoteDeleteControllerTest.TestBeans.class})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@TestPropertySource(properties = "erp.security.token=local-dev-token-change-me")
@DisplayName("SalesNoteDeleteController.delete")
class SalesNoteDeleteControllerTest {

    private static final String TOKEN = "local-dev-token-change-me";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DeleteSalesNoteUseCase useCase;

    @TestConfiguration
    static class TestBeans {

        @Bean
        SalesNoteDeleteController salesNoteDeleteController(DeleteSalesNoteUseCase useCase) {
            return new SalesNoteDeleteController(useCase);
        }
    }

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("a deleted note returns 204 with an empty body")
        void deletedNote_returns204WithAnEmptyBody() throws Exception {
            mvc.perform(delete("/api/sales-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent())
                    .andExpect(jsonPath("$").doesNotExist());

            // The exercise and the number reach the use case in the order the route carries them.
            verify(useCase).execute(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(42)));
        }

        @Test
        @DisplayName("an exercise written with two digits reaches the use case as it was written")
        void twoDigitExercise_reachesTheUseCaseAsItWasWritten() throws Exception {
            mvc.perform(delete("/api/sales-notes/26/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent());

            verify(useCase).execute(SalesNoteId.create(Exercise.create(26), NoteNumber.create(42)));
        }

        @Test
        @DisplayName("an exercise written with four digits reaches the use case as it was written")
        void fourDigitExercise_reachesTheUseCaseAsItWasWritten() throws Exception {
            mvc.perform(delete("/api/sales-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNoContent());

            verify(useCase).execute(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(42)));
        }
    }

    @Nested
    @DisplayName("error branches")
    class ErrorBranches {

        @Test
        @DisplayName("an already invoiced note returns 409 with {error,message}")
        void alreadyInvoiced_returns409() throws Exception {
            doThrow(new SalesNoteAlreadyInvoicedException(SalesNoteId.create(2026, 42)))
                    .when(useCase).execute(any());

            mvc.perform(delete("/api/sales-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("already_invoiced"))
                    .andExpect(jsonPath("$.message").value(containsString("already invoiced")));
        }

        @Test
        @DisplayName("an unknown note returns 404 with {error,message}")
        void unknownNote_returns404() throws Exception {
            doThrow(new SalesNoteNotFoundException(2026, 42)).when(useCase).execute(any());

            mvc.perform(delete("/api/sales-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("2026/42")));
        }

        @Test
        @DisplayName("an unexpected domain error returns 422 with error validation")
        void unexpectedDomainError_returns422() throws Exception {
            doThrow(new DomainException("boom") {
            }).when(useCase).execute(any());

            mvc.perform(delete("/api/sales-notes/2026/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.error").value("validation"))
                    .andExpect(jsonPath("$.message").value(containsString("boom")));
        }

        @Test
        @DisplayName("an exercise written with three digits returns 400 with error validation and never invokes the use case")
        void malformedExercise_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(delete("/api/sales-notes/123/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));

            verify(useCase, never()).execute(any());
        }

        @Test
        @DisplayName("a syntactically valid exercise whose note does not exist returns 404 with error not_found")
        void validExerciseWithAnUnknownNote_returns404() throws Exception {
            doThrow(new SalesNoteNotFoundException(26, 42)).when(useCase).execute(any());

            mvc.perform(delete("/api/sales-notes/26/42")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("not_found"))
                    .andExpect(jsonPath("$.message").value(containsString("26/42")));
        }

        @Test
        @DisplayName("an invalid note number returns 400 with error validation and never invokes the use case")
        void invalidNoteNumber_returns400WithoutInvokingUseCase() throws Exception {
            mvc.perform(delete("/api/sales-notes/2026/0")
                            .header("Authorization", "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("validation"));

            verify(useCase, never()).execute(any());
        }

        @Test
        @DisplayName("a technical failure of the ERP returns 503 with error technical_error")
        void technicalFailure_returns503WithTechnicalError() throws Exception {
            doThrow(new TechnicalFailureException("connectivity: db down"))
                    .when(useCase).execute(any());

            mvc.perform(delete("/api/sales-notes/2026/42")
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
            mvc.perform(delete("/api/sales-notes/2026/42"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
