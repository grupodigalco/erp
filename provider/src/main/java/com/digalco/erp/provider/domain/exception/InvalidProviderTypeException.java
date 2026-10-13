package com.digalco.erp.provider.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProviderTypeException extends DomainException {

    private final String code;

    public InvalidProviderTypeException(String code) {
        super("Invalid provider type: '" + code + "'");
        this.code = code;
    }

    public String code() {
        return code;
    }
}