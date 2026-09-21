package com.digalco.erp.shared.infrastructure.external.wingest.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TrimmedStringConverter}. Mirrors the customer copy —
 * the converter is byte-for-byte identical to the one in the customer's
 * Wingest adapter; the only difference is the package declaration.
 */
@DisplayName("TrimmedStringConverter (Wingest char(N) trim)")
class TrimmedStringConverterTest {

    private final TrimmedStringConverter converter = new TrimmedStringConverter();

    @Nested
    @DisplayName("convertToEntityAttribute (read)")
    class ReadDirection {

        @Test
        @DisplayName("trims leading and trailing whitespace")
        void trimsBothSides() {
            assertThat(converter.convertToEntityAttribute("  ESP  ")).isEqualTo("ESP");
            assertThat(converter.convertToEntityAttribute("15165     ")).isEqualTo("15165");
        }

        @Test
        @DisplayName("null passes through untouched")
        void nullPassThrough() {
            assertThat(converter.convertToEntityAttribute(null)).isNull();
        }

        @Test
        @DisplayName("already-trimmed values pass through unchanged")
        void idempotent() {
            assertThat(converter.convertToEntityAttribute("ESP")).isEqualTo("ESP");
        }

        @Test
        @DisplayName("empty string preserved (intentional: all-spaces char(N) yields \"\")")
        void emptyPreserved() {
            assertThat(converter.convertToEntityAttribute("")).isEqualTo("");
        }

        @Test
        @DisplayName("internal whitespace preserved (only edge whitespace trimmed)")
        void internalWhitespacePreserved() {
            assertThat(converter.convertToEntityAttribute("  ES PA  ")).isEqualTo("ES PA");
        }

        @Test
        @DisplayName("trim is idempotent — applying it twice yields the same value")
        void trimIdempotent() {
            String once = converter.convertToEntityAttribute("  ESP  ");
            String twice = converter.convertToEntityAttribute(once);
            assertThat(twice).isEqualTo(once);
        }
    }

    @Nested
    @DisplayName("convertToDatabaseColumn (write)")
    class WriteDirection {

        @Test
        @DisplayName("trims leading and trailing whitespace before write")
        void trimsBothSides() {
            assertThat(converter.convertToDatabaseColumn("  ESP  ")).isEqualTo("ESP");
        }

        @Test
        @DisplayName("null passes through untouched")
        void nullPassThrough() {
            assertThat(converter.convertToDatabaseColumn(null)).isNull();
        }

        @Test
        @DisplayName("already-trimmed values pass through unchanged")
        void idempotent() {
            assertThat(converter.convertToDatabaseColumn("ESP")).isEqualTo("ESP");
        }
    }
}
