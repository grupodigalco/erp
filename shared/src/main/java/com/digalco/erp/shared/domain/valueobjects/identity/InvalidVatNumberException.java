package com.digalco.erp.shared.domain.valueobjects.identity;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidVatNumberException extends DomainException {

    public InvalidVatNumberException() {
        super("vatNumber es obligatorio: country y value no pueden ser null");
    }
}