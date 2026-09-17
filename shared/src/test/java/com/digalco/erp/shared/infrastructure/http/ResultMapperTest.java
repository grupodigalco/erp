package com.digalco.erp.shared.infrastructure.http;

import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generic {@link ResultMapper}.
 * <p>
 * The mapper is parameterised over the error type {@code E}. Tests use a
 * small sealed hierarchy to pin the dispatch contract:
 * <ul>
 *   <li>{@link Result.Ok} → supplier's body (lazy).</li>
 *   <li>{@link Result.Error} → errorMapper's response; supplier is NOT
 *       invoked.</li>
 * </ul>
 */
@DisplayName("ResultMapper (generic)")
class ResultMapperTest {

    /** Tiny error hierarchy for the test. */
    sealed interface SampleError {
        record ValidationError(String message) implements SampleError {}
        record NotFound() implements SampleError {}
        record TechnicalError(String message) implements SampleError {}
    }

    private static Function<SampleError, ResponseEntity<?>> sampleErrorMapper() {
        return err -> switch (err) {
            case SampleError.ValidationError v -> {
                Map<String, Object> body = Map.of("error", "validation", "message", v.message());
                yield ResponseEntity.status(422).body(body);
            }
            case SampleError.NotFound n -> ResponseEntity.notFound().build();
            case SampleError.TechnicalError t -> ResponseEntity.status(503).build();
        };
    }

    @Nested
    @DisplayName("Ok branch")
    class OkBranch {

        @Test
        @DisplayName("Ok → 200 with the supplier's body")
        void ok_200_withBody() {
            String body = "the-synced-customer";
            ResponseEntity<?> response = ResultMapper.toResponse(
                    new Result.Ok<String, SampleError>(body),
                    sampleErrorMapper(),
                    () -> ResponseEntity.ok(body));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(body);
        }

        @Test
        @DisplayName("Ok → supplier is invoked exactly once (lazy body)")
        void ok_supplier_invokedLazily() {
            int[] calls = {0};
            Supplier<ResponseEntity<?>> bodySupplier = () -> {
                calls[0]++;
                return ResponseEntity.ok("ok");
            };
            ResponseEntity<?> response = ResultMapper.toResponse(
                    new Result.Ok<String, SampleError>("x"),
                    sampleErrorMapper(),
                    bodySupplier);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(calls[0]).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Error branch")
    class ErrorBranch {

        @Test
        @DisplayName("ValidationError → 422 via the error mapper")
        void validation_422() {
            ResponseEntity<?> response = ResultMapper.toResponse(
                    new Result.Error<String, SampleError>(
                            new SampleError.ValidationError("vatNumber inválido")),
                    sampleErrorMapper(),
                    () -> ResponseEntity.ok("unused"));
            // Compare by numeric code: Spring 6 renamed UNPROCESSABLE_ENTITY
            // to UNPROCESSABLE_CONTENT (still 422).
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.valueOf(422));
            @SuppressWarnings("unchecked")
            Map<String, Object> body = (Map<String, Object>) response.getBody();
            assertThat(body).containsEntry("error", "validation");
            assertThat(body).containsEntry("message", "vatNumber inválido");
        }

        @Test
        @DisplayName("NotFound → 404 via the error mapper")
        void notFound_404() {
            ResponseEntity<?> response = ResultMapper.toResponse(
                    new Result.Error<String, SampleError>(new SampleError.NotFound()),
                    sampleErrorMapper(),
                    () -> ResponseEntity.ok("unused"));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("TechnicalError → 503 via the error mapper")
        void technical_503() {
            ResponseEntity<?> response = ResultMapper.toResponse(
                    new Result.Error<String, SampleError>(
                            new SampleError.TechnicalError("ERP down")),
                    sampleErrorMapper(),
                    () -> ResponseEntity.ok("unused"));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        }

        @Test
        @DisplayName("Error → okBody supplier is NOT invoked (eager short-circuit)")
        void error_supplierNotInvoked() {
            int[] calls = {0};
            Supplier<ResponseEntity<?>> bodySupplier = () -> {
                calls[0]++;
                return ResponseEntity.ok("ok");
            };
            ResultMapper.toResponse(
                    new Result.Error<String, SampleError>(
                            new SampleError.ValidationError("x")),
                    sampleErrorMapper(),
                    bodySupplier);
            assertThat(calls[0]).isEqualTo(0);
        }
    }
}