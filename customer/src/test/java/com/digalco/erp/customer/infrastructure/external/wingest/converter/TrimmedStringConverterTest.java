package com.digalco.erp.customer.infrastructure.external.wingest.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TrimmedStringConverterTest {

    private final TrimmedStringConverter converter = new TrimmedStringConverter();

    @Test
    @DisplayName("trim trailing spaces on read (entity attribute)")
    void trimsTrailingSpacesOnRead() {
        assertThat(converter.convertToEntityAttribute("X  ")).isEqualTo("X");
    }

    @Test
    @DisplayName("trim trailing spaces on write (database column)")
    void trimsTrailingSpacesOnWrite() {
        assertThat(converter.convertToDatabaseColumn("X  ")).isEqualTo("X");
    }

    @Test
    @DisplayName("null passes through unchanged on read")
    void nullPassesThroughOnRead() {
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    @DisplayName("null passes through unchanged on write")
    void nullPassesThroughOnWrite() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }

    @Test
    @DisplayName("idempotent on already-trimmed values (both directions)")
    void idempotentOnAlreadyTrimmed() {
        assertThat(converter.convertToEntityAttribute("X")).isEqualTo("X");
        assertThat(converter.convertToDatabaseColumn("X")).isEqualTo("X");
    }

    @Test
    @DisplayName("empty string preserved (both directions)")
    void emptyStringPreserved() {
        assertThat(converter.convertToDatabaseColumn("")).isEmpty();
        assertThat(converter.convertToEntityAttribute("")).isEmpty();
    }

    @Test
    @DisplayName("leading whitespace trimmed defensively on read")
    void leadingWhitespaceTrimmedOnRead() {
        assertThat(converter.convertToEntityAttribute("  X")).isEqualTo("X");
    }
}
