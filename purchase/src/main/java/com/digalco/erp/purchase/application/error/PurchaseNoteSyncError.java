package com.digalco.erp.purchase.application.error;

import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.ProviderCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;

public sealed interface PurchaseNoteSyncError
        permits PurchaseNoteSyncError.AlreadyInvoiced,
                PurchaseNoteSyncError.ProviderNotFound,
                PurchaseNoteSyncError.PaymentMethodNotFound,
                PurchaseNoteSyncError.ProductNotFound,
                PurchaseNoteSyncError.DomainValidationError {

    record AlreadyInvoiced(PurchaseNoteId id) implements PurchaseNoteSyncError {
    }

    record ProviderNotFound(ProviderCode providerCode) implements PurchaseNoteSyncError {
    }

    record PaymentMethodNotFound(PaymentMethodCode paymentMethodCode) implements PurchaseNoteSyncError {
    }

    record ProductNotFound(String productCode) implements PurchaseNoteSyncError {
    }

    record DomainValidationError(String message) implements PurchaseNoteSyncError {
    }
}
