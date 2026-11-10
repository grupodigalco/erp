package com.digalco.erp.shared.domain.exception;

// It is deliberately not a DomainException: that is the guarantee that no catch of DomainException
// degrades a technical failure into a 422.
public class TechnicalFailureException extends RuntimeException {

    // The accessor stays because the technical code of the SQL translator and its test read the
    // message through it, and the transport layer renders getMessage() as the error payload.
    private final String message;

    public TechnicalFailureException(String message) {
        super(message);
        this.message = message;
    }

    public String message() {
        return message;
    }
}
