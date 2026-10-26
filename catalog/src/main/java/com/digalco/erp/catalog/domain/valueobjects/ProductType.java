package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidProductTypeException;

public enum ProductType {
    CATALOGO,
    ESCAPARATE,
    KIT,
    PACK,
    PAVA,
    PROST,
    RESIDUO,
    SERVICIO,
    AMPLIACION,
    GARANTIA;

    public static ProductType parse(String raw) {
        if (raw == null) {
            throw new InvalidProductTypeException(raw, "must not be null");
        }
        if (raw.isBlank()) {
            throw new InvalidProductTypeException(raw, "must not be blank");
        }
        for (ProductType type : values()) {
            if (type.name().equalsIgnoreCase(raw)) {
                return type;
            }
        }
        throw new InvalidProductTypeException(raw, "unknown product type");
    }
}
