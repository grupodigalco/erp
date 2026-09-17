package com.digalco.erp.shared.infrastructure.http;

import com.digalco.erp.shared.result.Result;
import org.springframework.http.ResponseEntity;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Maps a {@link Result} returned by any bridge use case to an HTTP
 * {@link ResponseEntity}. Lives in {@code shared/} because it is
 * generic over the error type and depends only on {@link Result}.
 * <p>
 * Contract:
 * <ul>
 *   <li>{@link Result.Ok} → the response produced by {@code okBody.get()}
 *       (invoked lazily — never when the result is an error).</li>
 *   <li>Any {@link Result.Error} → the response produced by
 *       {@code errorMapper.apply(cause)}; the {@code okBody} supplier is
 *       <strong>not</strong> invoked.</li>
 * </ul>
 * Unexpected {@link RuntimeException}s are NOT caught — they propagate
 * to Spring's default 500 handler.
 */
public final class ResultMapper {

    private ResultMapper() {
    }

    /**
     * Translate a {@link Result} to its HTTP response.
     *
     * @param <T>         the success value type
     * @param <E>         the error cause type
     * @param result      the outcome of the use case
     * @param errorMapper maps an error cause to its HTTP response (invoked
     *                    only when {@code result} is an error)
     * @param okBody      supplier of the 200 response (invoked only when
     *                    {@code result} is {@link Result.Ok})
     * @return the appropriate HTTP response
     */
    public static <T, E> ResponseEntity<?> toResponse(
            Result<T, E> result,
            Function<? super E, ? extends ResponseEntity<?>> errorMapper,
            Supplier<ResponseEntity<?>> okBody) {
        return switch (result) {
            case Result.Ok<T, E> ok -> okBody.get();
            case Result.Error<T, E> err -> errorMapper.apply(err.cause());
        };
    }
}