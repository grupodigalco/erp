package com.digalco.erp.shared.domain.exception;

public abstract class ConflictException extends DomainException implements ErrorCodeAware {

    private final String errorCode;

    protected ConflictException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    @Override
    public String errorCode() {
        return errorCode;
    }
}
