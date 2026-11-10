package com.digalco.erp.shared.application.ports;

public sealed interface TechnicalError
        permits TechnicalError.PersistenceFailure {

    String message();

    record PersistenceFailure(String message) implements TechnicalError {
    }
}
