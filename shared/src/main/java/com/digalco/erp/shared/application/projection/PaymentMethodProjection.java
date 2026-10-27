package com.digalco.erp.shared.application.projection;

public record PaymentMethodProjection(
        String paymentMethodCode,
        String description,
        boolean recalculatePayments) {
}