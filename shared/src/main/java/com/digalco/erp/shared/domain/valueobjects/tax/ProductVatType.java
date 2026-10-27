package com.digalco.erp.shared.domain.valueobjects.tax;

import java.util.Locale;
import java.util.Optional;

public enum ProductVatType {

    NORMAL("N", "Normal"),
    REDUCED("R", "Reducido"),
    SUPER_REDUCED("S", "Super-Reducido"),
    SPECIAL("L", "Especial"),
    SUPER_REDUCED_SPECIAL("T", "Super-Reducido-Especial");

    private final String code;
    private final String description;

    ProductVatType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String code() {
        return code;
    }

    public String description() {
        return description;
    }

    public static ProductVatType fromCode(String code) {
        return findByCode(code)
                .orElseThrow(() -> new InvalidProductVatTypeException(code));
    }

    // Lenient path (ADR-007): the read path hydrates rows written before the
    // type existed, so an unusable code is "absent", never an exception.
    public static Optional<ProductVatType> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        for (ProductVatType type : values()) {
            if (type.code.equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
