package com.digalco.erp.provider.application.ports;

public sealed interface ValidationError
        permits ValidationError.Generic {

    String message();

    record Generic(String message) implements ValidationError {
    }
}
