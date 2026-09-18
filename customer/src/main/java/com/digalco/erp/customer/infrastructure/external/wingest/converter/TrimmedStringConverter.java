package com.digalco.erp.customer.infrastructure.external.wingest.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Trims whitespace on both read and write for Wingest {@code char(N)} columns
 * whose values arrive padded with spaces from the JDBC driver.
 *
 * <p>Idempotent on already-trimmed values; null-safe both directions; preserves
 * empty strings (a {@code char(N)} containing all spaces would yield an empty
 * string after trim — that is the intended semantics).
 *
 * <p>Not declared with {@code autoApply = true} so that {@code @Convert} must
 * be applied per char(N) field — varchar columns must NOT trigger this trim.
 */
@Converter
public final class TrimmedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute == null ? null : attribute.trim();
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return dbData == null ? null : dbData.trim();
    }
}
