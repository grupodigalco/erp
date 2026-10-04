package com.digalco.erp.shared.result;

public sealed interface Result<T, E> permits Result.Ok, Result.Error {

    record Ok<T, E>(T value) implements Result<T, E> {
    }

    record Error<T, E>(E cause) implements Result<T, E> {
    }
}
