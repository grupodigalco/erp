package com.digalco.erp.shared.application.usecase;

public sealed interface PostalCodeError
        permits PostalCodeError.NotFound,
                PostalCodeError.Validation,
                PostalCodeError.Technical {

    record NotFound() implements PostalCodeError {
    }

    record Validation(String message) implements PostalCodeError {
    }

    record Technical(String message) implements PostalCodeError {
    }
}
