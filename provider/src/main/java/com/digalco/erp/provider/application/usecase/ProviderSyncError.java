package com.digalco.erp.provider.application.usecase;

public sealed interface ProviderSyncError
        permits ProviderSyncError.MalformedPayload,
                ProviderSyncError.ValidationError,
                ProviderSyncError.TechnicalError {

    // The payload could not be interpreted (an unknown wire token, for instance).
    record MalformedPayload(String message) implements ProviderSyncError {
    }

    record ValidationError(String message) implements ProviderSyncError {
    }

    record TechnicalError(String message) implements ProviderSyncError {
    }
}
