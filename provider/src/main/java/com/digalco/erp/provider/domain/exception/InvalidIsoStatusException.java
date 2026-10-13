package com.digalco.erp.provider.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidIsoStatusException extends DomainException {

    private final String code;

    public InvalidIsoStatusException(String code) {
        super("Invalid ISO status: '" + code + "'");
        this.code = code;
    }

    public String code() {
        return code;
    }
}