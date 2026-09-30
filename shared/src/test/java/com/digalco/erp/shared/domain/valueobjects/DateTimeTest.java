package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DateTime}.
 * <p>
 * The VO is a thin wrapper around {@link LocalDateTime} with the
 * project's canonical format ({@code dd-MM-yyyy HH:mm:ss}). It
 * validates <em>shape only</em> (the format on parse); domain rules
 * (e.g. "not in the future") live in a domain-specific VO that
 * composes this one.
 */
@DisplayName("DateTime value object")
class DateTimeTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("of(LocalDateTime) wraps the value verbatim")
        void ofLocalDateTime_wraps() {
            LocalDateTime ldt = LocalDateTime.of(2024, 1, 15, 9, 30, 0);
            assertThat(DateTime.of(ldt).value()).isEqualTo(ldt);
        }

        @Test
        @DisplayName("of(String) parses the canonical format")
        void ofString_parses() {
            assertThat(DateTime.of("15-01-2024 09:30:00").value())
                    .isEqualTo(LocalDateTime.of(2024, 1, 15, 9, 30, 0));
        }

        @Test
        @DisplayName("now() returns the current LocalDateTime (within a small window)")
        void now_returnsCurrentDateTime() {
            LocalDateTime before = LocalDateTime.now();
            DateTime now = DateTime.now();
            LocalDateTime after = LocalDateTime.now();
            assertThat(now.value()).isBetween(before, after);
        }

        @Test
        @DisplayName("null passes through (callers may need nullable)")
        void nullPassthrough() {
            assertThat(DateTime.of((LocalDateTime) null)).isNull();
            assertThat(DateTime.of((String) null)).isNull();
        }
    }

    @Nested
    @DisplayName("formatted")
    class Formatted {

        @Test
        @DisplayName("formatted() renders the canonical pattern dd-MM-yyyy HH:mm:ss")
        void formatted_rendersCanonical() {
            assertThat(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0)).formatted())
                    .isEqualTo("15-01-2024 09:30:00");
        }

        @Test
        @DisplayName("parse(formatted(d)) is idempotent — round-trip")
        void roundTrip_parseFormattedIsIdentity() {
            DateTime original = DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0));
            DateTime parsed = DateTime.of(original.formatted());
            assertThat(parsed).isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("parse failures")
    class ParseFailures {

        @ParameterizedTest(name = "malformed input → DateTimeParseException ({0})")
        @ValueSource(strings = {
                "2024-01-15 09:30:00",  // ISO date, wrong field order
                "15/01/2024 09:30:00",  // wrong separator
                "15-1-2024 9:30:0",     // missing zero-padding
                "31-02-2024 09:30:00"   // invalid day for February
        })
        @DisplayName("malformed strings throw DateTimeParseException")
        void malformed_throws(String candidate) {
            assertThatThrownBy(() -> DateTime.of(candidate))
                    .isInstanceOf(java.time.format.DateTimeParseException.class);
        }
    }

    @Test
    @DisplayName("Two DateTime instances with the same LocalDateTime are equal (record semantics)")
    void equality_byValue() {
        assertThat(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0)))
                .isEqualTo(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0)));
        assertThat(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0)).hashCode())
                .isEqualTo(DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0)).hashCode());
    }

    @Nested
    @DisplayName("bypass construction (new DateTime(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new DateTime(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            DateTime d = new DateTime(null);
            assertThat(d).isNotNull();
            assertThat(d.value()).isNull();
        }

        @Test
        @DisplayName("new DateTime(LocalDateTime) preserves verbatim — no parsing, no checks")
        void preservesVerbatim() {
            LocalDateTime ldt = LocalDateTime.of(2024, 1, 15, 9, 30, 0);
            assertThat(new DateTime(ldt).value()).isEqualTo(ldt);
        }
    }
}