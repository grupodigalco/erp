package com.digalco.erp.provider.application.usecase;

public sealed interface ProviderSyncError
        permits ProviderSyncError.NotFound,
                ProviderSyncError.ValidationError,
                ProviderSyncError.TechnicalError {

    record NotFound() implements ProviderSyncError {
    }

    record ValidationError(String message) implements ProviderSyncError {
    }

    record TechnicalError(String message) implements ProviderSyncError {
    }
}
