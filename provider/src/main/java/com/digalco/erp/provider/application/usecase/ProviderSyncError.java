package com.digalco.erp.provider.application.usecase;

public sealed interface ProviderSyncError
        permits ProviderSyncError.ValidationError,
                ProviderSyncError.TechnicalError {

    record ValidationError(String message) implements ProviderSyncError {
    }

    record TechnicalError(String message) implements ProviderSyncError {
    }
}
