package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaisException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link Pais} (design §4.2 / §4.5):
 * <ul>
 *   <li>{@code value} is non-null.</li>
 *   <li>After trim and upper-case, length is exactly {@code 3} (ISO 3166-1 alpha-3).</li>
 *   <li>Value matches {@code [A-Z0-9]{3}} after upper-case (numeric suffix allowed per
 *       ISO 3166-1 numeric codes).</li>
 *   <li>Construction auto-upper-cases — domain never has to think about casing.</li>
 * </ul>
 */
@DisplayName("Pais value object")
class PaisTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("upper-case alpha-3 is accepted verbatim")
        void upperAlpha3_accepted() {
            Pais pais = new Pais("ESP");
            assertThat(pais.value()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("mixed case is auto-uppercased")
        void mixedCase_autoUppercased() {
            assertThat(new Pais("esp").value()).isEqualTo("ESP");
            assertThat(new Pais("EsP").value()).isEqualTo("ESP");
            assertThat(new Pais("eSp").value()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("padded alpha-3 is trimmed on construction")
        void padded_trimmed() {
            assertThat(new Pais("  ESP  ").value()).isEqualTo("ESP");
            assertThat(new Pais("ESP ").value()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("ISO 3166-1 numeric code (e.g. 808) is accepted")
        void numericCode_accepted() {
            assertThat(new Pais("808").value()).isEqualTo("808");
            assertThat(new Pais("ES1").value()).isEqualTo("ES1");
            assertThat(new Pais("2a4").value()).isEqualTo("2A4");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidPaisException")
        void null_rejected() {
            assertThatThrownBy(() -> new Pais(null))
                    .isInstanceOf(InvalidPaisException.class);
        }

        @Test
        @DisplayName("length != 3 throws InvalidPaisException (too short)")
        void tooShort_rejected() {
            assertThatThrownBy(() -> new Pais("ES"))
                    .isInstanceOf(InvalidPaisException.class);
        }

        @Test
        @DisplayName("length != 3 throws InvalidPaisException (too long)")
        void tooLong_rejected() {
            assertThatThrownBy(() -> new Pais("ESPA"))
                    .isInstanceOf(InvalidPaisException.class);
        }

        @Test
        @DisplayName("non-alphanumeric character throws InvalidPaisException")
        void nonAlphanumeric_rejected() {
            assertThatThrownBy(() -> new Pais("ES!"))
                    .isInstanceOf(InvalidPaisException.class);
            assertThatThrownBy(() -> new Pais("E-P"))
                    .isInstanceOf(InvalidPaisException.class);
        }

        @ParameterizedTest(name = "whitespace-only input {0} is trimmed to empty then rejected")
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("whitespace-only strings throw InvalidPaisException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> new Pais(input))
                    .isInstanceOf(InvalidPaisException.class);
        }
    }

    @Nested
    @DisplayName("equality semantics")
    class Equality {

        @Test
        @DisplayName("two Pais instances with the same canonical form are equal")
        void sameCanonicalForm_equal() {
            assertThat(new Pais("ESP")).isEqualTo(new Pais("ESP"));
            assertThat(new Pais("ESP")).isEqualTo(new Pais("esp"));
            assertThat(new Pais("ESP")).isEqualTo(new Pais("  ESP  "));
            assertThat(new Pais("ESP").hashCode()).isEqualTo(new Pais("esp").hashCode());
        }
    }
}
