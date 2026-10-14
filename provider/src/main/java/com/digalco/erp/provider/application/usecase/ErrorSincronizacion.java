package com.digalco.erp.provider.application.usecase;

public sealed interface ErrorSincronizacion
        permits ErrorSincronizacion.NotFound,
                ErrorSincronizacion.ValidationError,
                ErrorSincronizacion.TechnicalError {

    record NotFound() implements ErrorSincronizacion {
    }

    record ValidationError(String message) implements ErrorSincronizacion {
    }

    record TechnicalError(String message) implements ErrorSincronizacion {
    }
}
