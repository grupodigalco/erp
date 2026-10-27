package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidProductTypeException;

import java.util.Locale;
import java.util.Optional;

public enum ProductType {
    CATALOG("CATALOGO"),
    SHOWCASE("ESCAPARATE"),
    KIT("KIT"),
    PACK("PACK"),
    PAVA("PAVA"),
    PROST("PROST"),
    RESIDUE("RESIDUO"),
    SERVICE("SERVICIO"),
    EXTENSION("AMPLIACION"),
    WARRANTY("GARANTIA");

    private final String code;

    ProductType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static ProductType parse(String raw) {
        if (raw == null) {
            throw new InvalidProductTypeException(raw, "must not be null");
        }
        if (raw.isBlank()) {
            throw new InvalidProductTypeException(raw, "must not be blank");
        }
        return findByCode(raw)
                .orElseThrow(() -> new InvalidProductTypeException(raw, "unknown product type"));
    }

    // The code is the Datom wire value, not the constant name: the two are
    // decoupled so the Java side stays in English without touching the REST
    // contract. Lookups are case-insensitive because Datom may send either.
    public static Optional<ProductType> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        for (ProductType type : values()) {
            if (type.code.equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
