package com.digalco.erp.shared.domain.exception;

public class TechnicalFailureException extends RuntimeException {

    private final String message;

    public TechnicalFailureException(String message) {
        super(message);
        this.message = message;
    }

    public String message() {
        return message;
    }
}
