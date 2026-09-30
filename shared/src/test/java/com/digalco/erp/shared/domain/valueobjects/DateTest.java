package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Date}.
 * <p>
 * The VO is a thin wrapper around {@link LocalDate} with the project's
 * canonical format ({@code dd-MM-yyyy}). It validates <em>shape only</em>
 * (format on parse); date arithmetic and validation live in the
 * domain-specific VO that composes this one.
 */
@DisplayName("Date value object")
class DateTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("of(LocalDate) wraps the value verbatim")
        void ofLocalDate_wraps() {
            LocalDate ld = LocalDate.of(2024, 1, 15);
            assertThat(Date.of(ld).value()).isEqualTo(ld);
        }

        @Test
        @DisplayName("of(String) parses the canonical format")
        void ofString_parses() {
            assertThat(Date.of("15-01-2024").value())
                    .isEqualTo(LocalDate.of(2024, 1, 15));
        }

        @Test
        @DisplayName("today() returns the current LocalDate")
        void today_returnsCurrentDate() {
            LocalDate before = LocalDate.now();
            Date today = Date.today();
            LocalDate after = LocalDate.now();
            assertThat(today.value()).isBetween(before, after);
        }

        @Test
        @DisplayName("null passes through (callers may need nullable)")
        void nullPassthrough() {
            assertThat(Date.of((LocalDate) null)).isNull();
            assertThat(Date.of((String) null)).isNull();
        }
    }

    @Nested
    @DisplayName("formatted")
    class Formatted {

        @Test
        @DisplayName("formatted() renders the canonical pattern dd-MM-yyyy")
        void formatted_rendersCanonical() {
            assertThat(Date.of(LocalDate.of(2024, 1, 15)).formatted())
                    .isEqualTo("15-01-2024");
        }

        @Test
        @DisplayName("parse(formatted(d)) is idempotent — round-trip")
        void roundTrip_parseFormattedIsIdentity() {
            Date original = Date.of(LocalDate.of(2024, 1, 15));
            Date parsed = Date.of(original.formatted());
            assertThat(parsed).isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("parse failures")
    class ParseFailures {

        @ParameterizedTest(name = "malformed input → DateTimeParseException ({0})")
        @ValueSource(strings = {
                "2024-01-15",    // ISO format, wrong field order
                "15/01/2024",    // wrong separator
                "15-1-2024",     // missing zero-padding
                "31-02-2024"     // invalid day for February
        })
        @DisplayName("malformed strings throw DateTimeParseException")
        void malformed_throws(String candidate) {
            assertThatThrownBy(() -> Date.of(candidate))
                    .isInstanceOf(java.time.format.DateTimeParseException.class);
        }
    }

    @Test
    @DisplayName("Two Date instances with the same LocalDate are equal (record semantics)")
    void equality_byValue() {
        assertThat(Date.of(LocalDate.of(2024, 1, 15)))
                .isEqualTo(Date.of(LocalDate.of(2024, 1, 15)));
        assertThat(Date.of(LocalDate.of(2024, 1, 15)).hashCode())
                .isEqualTo(Date.of(LocalDate.of(2024, 1, 15)).hashCode());
    }

    @Nested
    @DisplayName("bypass construction (new Date(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Date(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            Date d = new Date(null);
            assertThat(d).isNotNull();
            assertThat(d.value()).isNull();
        }

        @Test
        @DisplayName("new Date(LocalDate) preserves verbatim — no parsing, no checks")
        void preservesVerbatim() {
            LocalDate ld = LocalDate.of(2024, 1, 15);
            assertThat(new Date(ld).value()).isEqualTo(ld);
        }
    }
}