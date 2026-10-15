package com.digalco.erp.provider.infrastructure.erp.wingest.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TrimmedStringConverter (JPA AttributeConverter — symmetric trim on read and write)")
class TrimmedStringConverterTest {

    private final TrimmedStringConverter converter = new TrimmedStringConverter();

    @Nested
    @DisplayName("convertToDatabaseColumn (write path)")
    class ConvertToDatabaseColumn {

        @Test
        @DisplayName("trim trailing spaces on write (database column)")
        void trimsTrailingSpacesOnWrite() {
            assertThat(converter.convertToDatabaseColumn("X  ")).isEqualTo("X");
        }

        @Test
        @DisplayName("null passes through unchanged on write")
        void nullPassesThroughOnWrite() {
            assertThat(converter.convertToDatabaseColumn(null)).isNull();
        }

        @Test
        @DisplayName("idempotent on already-trimmed values on write")
        void idempotentOnAlreadyTrimmedOnWrite() {
            assertThat(converter.convertToDatabaseColumn("X")).isEqualTo("X");
        }

        @Test
        @DisplayName("empty string preserved on write")
        void emptyStringPreservedOnWrite() {
            assertThat(converter.convertToDatabaseColumn("")).isEmpty();
        }

        @Test
        @DisplayName("leading whitespace trimmed defensively on write")
        void leadingWhitespaceTrimmedOnWrite() {
            assertThat(converter.convertToDatabaseColumn("  X")).isEqualTo("X");
        }
    }

    @Nested
    @DisplayName("convertToEntityAttribute (read path)")
    class ConvertToEntityAttribute {

        @Test
        @DisplayName("trim trailing spaces on read (entity attribute)")
        void trimsTrailingSpacesOnRead() {
            assertThat(converter.convertToEntityAttribute("X  ")).isEqualTo("X");
        }

        @Test
        @DisplayName("null passes through unchanged on read")
        void nullPassesThroughOnRead() {
            assertThat(converter.convertToEntityAttribute(null)).isNull();
        }

        @Test
        @DisplayName("idempotent on already-trimmed values on read")
        void idempotentOnAlreadyTrimmedOnRead() {
            assertThat(converter.convertToEntityAttribute("X")).isEqualTo("X");
        }

        @Test
        @DisplayName("empty string preserved on read")
        void emptyStringPreservedOnRead() {
            assertThat(converter.convertToEntityAttribute("")).isEmpty();
        }

        @Test
        @DisplayName("leading whitespace trimmed defensively on read")
        void leadingWhitespaceTrimmedOnRead() {
            assertThat(converter.convertToEntityAttribute("  X")).isEqualTo("X");
        }
    }
}