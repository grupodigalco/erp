package com.digalco.erp.customer.application.usecase;

public sealed interface CustomerSyncError
        permits CustomerSyncError.NotFound,
                CustomerSyncError.ValidationError,
                CustomerSyncError.TechnicalError {

    record NotFound() implements CustomerSyncError {
    }

    record ValidationError(String message) implements CustomerSyncError {
    }

    record TechnicalError(String message) implements CustomerSyncError {
    }
}
