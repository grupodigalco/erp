package com.digalco.erp.shared.result;

/**
 * Discriminated union for the outcome of any use case in the bridge.
 * <p>
 * Use cases never throw checked or unchecked exceptions for business outcomes;
 * they return an {@link Ok} holding the value or an {@link Error} holding a
 * domain-specific error type. Each module defines its own error hierarchy
 * (e.g. {@code ErrorSincronizacion} in {@code customer}); the {@code E} type
 * parameter keeps the contract type-safe at the call site.
 *
 * @param <T> success value type
 * @param <E> error cause type
 */
public sealed interface Result<T, E> permits Result.Ok, Result.Error {

    /**
     * Successful outcome carrying the produced value.
     */
    record Ok<T, E>(T value) implements Result<T, E> {
    }

    /**
     * Failure outcome carrying the domain error cause.
     */
    record Error<T, E>(E cause) implements Result<T, E> {
    }
}
