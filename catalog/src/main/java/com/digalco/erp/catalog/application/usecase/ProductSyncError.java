package com.digalco.erp.catalog.application.usecase;

public sealed interface ProductSyncError
        permits ProductSyncError.NotFound,
                ProductSyncError.ValidationError,
                ProductSyncError.TechnicalError {

    record NotFound() implements ProductSyncError {
    }

    record ValidationError(String message) implements ProductSyncError {
    }

    record TechnicalError(String message) implements ProductSyncError {
    }
}
