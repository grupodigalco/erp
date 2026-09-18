package com.digalco.erp.customer.infrastructure.external.wingest.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public final class TrimmedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        throw new UnsupportedOperationException("TODO TASK-002");
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        throw new UnsupportedOperationException("TODO TASK-002");
    }
}