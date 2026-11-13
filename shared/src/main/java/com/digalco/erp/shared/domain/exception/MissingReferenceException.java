package com.digalco.erp.shared.domain.exception;

public abstract class MissingReferenceException extends DomainException implements ErrorCodeAware {

    private final String errorCode;

    protected MissingReferenceException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    @Override
    public String errorCode() {
        return errorCode;
    }
}
