package com.digalco.erp.sales.note.domain.valueobjects;

public enum WarrantyType {

    NONE,
    STANDARD,
    RETURN_PERIOD,
    EXTENDED,
    IN_SITU;

    public boolean prints() {
        return this != NONE;
    }
}
