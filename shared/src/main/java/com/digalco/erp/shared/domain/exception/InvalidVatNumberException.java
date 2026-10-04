package com.digalco.erp.shared.domain.exception;

public final class InvalidVatNumberException extends DomainException {

    public InvalidVatNumberException() {
        super("vatNumber es obligatorio: country y value no pueden ser null");
    }
}