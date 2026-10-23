package com.digalco.erp.shared.infrastructure.http;

import com.digalco.erp.shared.result.Result;
import org.springframework.http.ResponseEntity;

import java.util.function.Function;
import java.util.function.Supplier;

public final class ResultMapper {

    private ResultMapper() {
    }

    public static <T, E> ResponseEntity<?> toResponse(
            Result<T, E> result,
            Function<? super E, ? extends ResponseEntity<?>> errorMapper,
            Function<? super T, ? extends ResponseEntity<?>> okMapper) {
        return switch (result) {
            case Result.Ok<T, E> ok -> okMapper.apply(ok.value());
            case Result.Error<T, E> err -> errorMapper.apply(err.cause());
        };
    }

    public static <T, E> ResponseEntity<?> toResponse(
            Result<T, E> result,
            Function<? super E, ? extends ResponseEntity<?>> errorMapper,
            Supplier<ResponseEntity<?>> okBody) {
        return toResponse(result, errorMapper, value -> okBody.get());
    }
}