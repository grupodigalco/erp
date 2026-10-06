package com.digalco.erp.customer.application.ports;

public sealed interface TechnicalError
        permits TechnicalError.PersistenceFailure {

    String message();

    record PersistenceFailure(String message) implements TechnicalError {
    }
}