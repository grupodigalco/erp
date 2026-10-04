package com.digalco.erp.shared.application.usecase;

public sealed interface PaymentMethodError
        permits PaymentMethodError.NotFound,
                PaymentMethodError.Validation,
                PaymentMethodError.Technical {

    record NotFound(String name) implements PaymentMethodError {
    }

    record Validation(String message) implements PaymentMethodError {
    }

    record Technical(String message) implements PaymentMethodError {
    }
}