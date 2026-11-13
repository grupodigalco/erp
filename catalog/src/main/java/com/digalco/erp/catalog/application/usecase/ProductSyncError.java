package com.digalco.erp.catalog.application.usecase;

public sealed interface ProductSyncError
        permits ProductSyncError.ValidationError,
                ProductSyncError.TechnicalError {

    record ValidationError(String message) implements ProductSyncError {
    }

    record TechnicalError(String message) implements ProductSyncError {
    }
}
