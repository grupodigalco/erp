package com.digalco.erp.shared.domain.valueobjects.tax;

import java.util.Locale;
import java.util.Optional;

public enum ProductVatType {

    NORMAL("N"),
    REDUCED("R"),
    SUPER_REDUCED("S"),
    SPECIAL("L"),
    SUPER_REDUCED_SPECIAL("T");

    private final String code;

    ProductVatType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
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
