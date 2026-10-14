package com.digalco.erp.provider.application.ports;

public sealed interface SyncError
        permits SyncError.NotFound,
                SyncError.ValidationError,
                SyncError.TechnicalError {

    record NotFound() implements SyncError {
    }

    record ValidationError(String message) implements SyncError {
    }

    record TechnicalError(String message) implements SyncError {
    }
}
