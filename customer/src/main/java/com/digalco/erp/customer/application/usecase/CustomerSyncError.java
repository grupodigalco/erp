package com.digalco.erp.customer.application.usecase;

public sealed interface CustomerSyncError
        permits CustomerSyncError.ValidationError,
                CustomerSyncError.TechnicalError {

    record ValidationError(String message) implements CustomerSyncError {
    }

    record TechnicalError(String message) implements CustomerSyncError {
    }
}
