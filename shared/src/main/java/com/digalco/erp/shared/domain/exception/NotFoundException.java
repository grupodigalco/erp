package com.digalco.erp.shared.domain.exception;

public abstract class NotFoundException extends DomainException implements ErrorCodeAware {

    private static final String ERROR_CODE = "not_found";

    protected NotFoundException(String message) {
        super(message);
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
