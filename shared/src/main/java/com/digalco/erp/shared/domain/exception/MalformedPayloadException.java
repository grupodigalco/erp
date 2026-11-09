package com.digalco.erp.shared.domain.exception;

public abstract class MalformedPayloadException extends DomainException {

    protected MalformedPayloadException(String message) {
        super(message);
    }
}
