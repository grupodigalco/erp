package com.digalco.erp.shared.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.digalco.erp.shared.domain.exception.ConflictException;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.MissingReferenceException;
import com.digalco.erp.shared.domain.exception.NotFoundException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AdviceProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("an invalid argument returns 400 with error validation naming the field")
    void invalidArgument_returns400WithValidationNamingTheField() throws Exception {
        mvc.perform(post("/probe/invalid-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value(containsString("series")))
                .andExpect(jsonPath("$.message").value(containsString("must not be null")));
    }

    @Test
    @DisplayName("an unreadable body returns 400 with error validation")
    void unreadableBody_returns400WithValidation() throws Exception {
        mvc.perform(post("/probe/unreadable"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("a malformed payload returns 400 with error validation and the exception message")
    void malformedPayload_returns400WithValidation() throws Exception {
        mvc.perform(post("/probe/malformed"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value("malformed payload"));
    }

    @Test
    @DisplayName("a missing document returns 404 with error not_found")
    void missingDocument_returns404WithNotFound() throws Exception {
        mvc.perform(post("/probe/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"))
                .andExpect(jsonPath("$.message").value("sales note 2026/42 not found"));
    }

    @Test
    @DisplayName("a state conflict returns 409 with the error code of the exception")
    void stateConflict_returns409WithTheCodeOfTheException() throws Exception {
        mvc.perform(post("/probe/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("already_invoiced"))
                .andExpect(jsonPath("$.message").value("the note is already invoiced"));
    }

    @Test
    @DisplayName("a missing reference returns 422 with the error code of the exception")
    void missingReference_returns422WithTheCodeOfTheException() throws Exception {
        mvc.perform(post("/probe/missing-reference"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("customer_not_found"))
                .andExpect(jsonPath("$.message").value("customer 1001 not found"));
    }

    @Test
    @DisplayName("a plain domain error returns 422 with error validation")
    void plainDomainError_returns422WithValidation() throws Exception {
        mvc.perform(post("/probe/domain"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("validation"))
                .andExpect(jsonPath("$.message").value("boom"));
    }

    @Test
    @DisplayName("a technical failure returns 503 with error technical_error")
    void technicalFailure_returns503WithTechnicalError() throws Exception {
        mvc.perform(post("/probe/technical"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("technical_error"))
                .andExpect(jsonPath("$.message").value("connectivity: db down"));
    }

    @Test
    @DisplayName("an unexpected error is not handled by the advice and stays an error of the server")
    void unexpectedError_isNotHandledByTheAdvice() {
        assertThatThrownBy(() -> mvc.perform(post("/probe/unexpected")))
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("the advice declares no handler for the generic exception")
    void theAdviceDeclaresNoGenericExceptionHandler() {
        boolean catchAll = Arrays.stream(GlobalExceptionHandler.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(ExceptionHandler.class))
                .anyMatch(method -> {
                    Class<?>[] handled = method.getAnnotation(ExceptionHandler.class).value();
                    return Arrays.asList(handled).contains(Exception.class)
                            || Arrays.asList(handled).contains(Throwable.class);
                });

        assertThat(catchAll).isFalse();
    }

    @RestController
    static class AdviceProbeController {

        @PostMapping("/probe/invalid-argument")
        void invalidArgument() throws Exception {
            MethodParameter parameter = new MethodParameter(
                    AdviceProbeController.class.getDeclaredMethod("payloadEndpoint", ProbePayload.class), 0);
            BeanPropertyBindingResult bindingResult =
                    new BeanPropertyBindingResult(new ProbePayload(null), "payload");
            bindingResult.addError(new FieldError("payload", "series", null, false, null, null, "must not be null"));
            throw new MethodArgumentNotValidException(parameter, bindingResult);
        }

        @PostMapping("/probe/unreadable")
        void unreadable() {
            throw new HttpMessageNotReadableException("malformed json", (HttpInputMessage) null);
        }

        @PostMapping("/probe/malformed")
        void malformed() {
            throw new MalformedPayloadException("malformed payload") {
            };
        }

        @PostMapping("/probe/not-found")
        void notFound() {
            throw new NotFoundException("sales note 2026/42 not found") {
            };
        }

        @PostMapping("/probe/conflict")
        void conflict() {
            throw new ConflictException("already_invoiced", "the note is already invoiced") {
            };
        }

        @PostMapping("/probe/missing-reference")
        void missingReference() {
            throw new MissingReferenceException("customer_not_found", "customer 1001 not found") {
            };
        }

        @PostMapping("/probe/domain")
        void domain() {
            throw new DomainException("boom") {
            };
        }

        @PostMapping("/probe/technical")
        void technical() {
            throw new TechnicalFailureException("connectivity: db down");
        }

        @PostMapping("/probe/unexpected")
        void unexpected() {
            throw new IllegalStateException("unexpected failure");
        }

        void payloadEndpoint(ProbePayload payload) {
        }
    }

    record ProbePayload(String series) {
    }
}
