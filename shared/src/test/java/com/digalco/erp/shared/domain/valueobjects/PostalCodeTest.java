package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPostalCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link PostalCode} (design §4.1 / §4.5):
 * <ul>
 *   <li>{@code value} is non-null.</li>
 *   <li>After trim, length is in {@code [1, 10]} (Wingest {@code CODPOS} is {@code char(10)}).</li>
 *   <li>Construction trims the value — canonical form is held.</li>
 *   <li>Equality holds across padded forms (record semantics).</li>
 * </ul>
 */
@DisplayName("PostalCode value object")
class PostalCodeTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical 5-digit Spanish postal code is accepted")
        void typical_accepted() {
            PostalCode pc = new PostalCode("28001");
            assertThat(pc.value()).isEqualTo("28001");
        }

        @Test
        @DisplayName("single-character postal code is accepted")
        void singleChar_accepted() {
            PostalCode pc = new PostalCode("1");
            assertThat(pc.value()).isEqualTo("1");
        }

        @Test
        @DisplayName("ten-character postal code is accepted (boundary)")
        void tenChars_accepted() {
            PostalCode pc = new PostalCode("1234567890");
            assertThat(pc.value()).isEqualTo("1234567890");
        }

        @Test
        @DisplayName("padded input is trimmed on construction")
        void padded_trimmed() {
            PostalCode pc = new PostalCode("  28001  ");
            assertThat(pc.value()).isEqualTo("28001");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidPostalCodeException")
        void null_rejected() {
            assertThatThrownBy(() -> new PostalCode(null))
                    .isInstanceOf(InvalidPostalCodeException.class);
        }

        @Test
        @DisplayName("empty string throws InvalidPostalCodeException")
        void empty_rejected() {
            assertThatThrownBy(() -> new PostalCode(""))
                    .isInstanceOf(InvalidPostalCodeException.class);
        }

        @ParameterizedTest(name = "whitespace-only input {0} is trimmed to empty then rejected")
        @ValueSource(strings = {"   ", "\t", "\n", " \t\n "})
        @DisplayName("whitespace-only strings throw InvalidPostalCodeException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> new PostalCode(input))
                    .isInstanceOf(InvalidPostalCodeException.class);
        }

        @Test
        @DisplayName("eleven characters throws InvalidPostalCodeException")
        void tooLong_rejected() {
            assertThatThrownBy(() -> new PostalCode("12345678901"))
                    .isInstanceOf(InvalidPostalCodeException.class);
        }
    }

    @Nested
    @DisplayName("equality semantics")
    class Equality {

        @Test
        @DisplayName("two PostalCode instances with the same trimmed value are equal")
        void sameValue_equal() {
            assertThat(new PostalCode("28001")).isEqualTo(new PostalCode("28001"));
            assertThat(new PostalCode("28001").hashCode())
                    .isEqualTo(new PostalCode("28001").hashCode());
        }

        @Test
        @DisplayName("equality holds across padded forms — trim normalises them")
        void paddedForms_equal() {
            assertThat(new PostalCode("28001")).isEqualTo(new PostalCode("  28001  "));
            assertThat(new PostalCode("28001")).isEqualTo(new PostalCode("28001   "));
            assertThat(new PostalCode("28001")).isEqualTo(new PostalCode("   28001"));
        }

        @Test
        @DisplayName("trim is idempotent — applying it twice yields the same value")
        void trim_idempotent() {
            PostalCode pc = new PostalCode("  28001  ");
            // Compact constructor already trims; equality across a second construction
            // proves the form is canonical.
            assertThat(pc).isEqualTo(new PostalCode(pc.value()));
            assertThat(pc).isEqualTo(new PostalCode("   " + pc.value() + "   "));
        }
    }
}
