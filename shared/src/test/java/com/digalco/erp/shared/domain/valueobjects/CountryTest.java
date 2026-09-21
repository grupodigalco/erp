package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link Country} (design &sect;4.2 / &sect;4.5):
 * <ul>
 *   <li>{@code code} is non-null.</li>
 *   <li>After trim and upper-case, length is exactly {@code 3} (ISO 3166-1 alpha-3).</li>
 *   <li>Value matches {@code [A-Z0-9]{3}} after upper-case (numeric suffix allowed per
 *       ISO 3166-1 numeric codes).</li>
 *   <li>Construction auto-upper-cases &mdash; domain never has to think about casing.</li>
 * </ul>
 */
@DisplayName("Country value object")
class CountryTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("upper-case alpha-3 is accepted verbatim")
        void upperAlpha3_accepted() {
            Country country = new Country("ESP");
            assertThat(country.code()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("mixed case is auto-uppercased")
        void mixedCase_autoUppercased() {
            assertThat(new Country("esp").code()).isEqualTo("ESP");
            assertThat(new Country("EsP").code()).isEqualTo("ESP");
            assertThat(new Country("eSp").code()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("padded alpha-3 is trimmed on construction")
        void padded_trimmed() {
            assertThat(new Country("  ESP  ").code()).isEqualTo("ESP");
            assertThat(new Country("ESP ").code()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("ISO 3166-1 numeric code (e.g. 808) is accepted")
        void numericCode_accepted() {
            assertThat(new Country("808").code()).isEqualTo("808");
            assertThat(new Country("ES1").code()).isEqualTo("ES1");
            assertThat(new Country("2a4").code()).isEqualTo("2A4");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidCountryException")
        void null_rejected() {
            assertThatThrownBy(() -> new Country(null))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 3 throws InvalidCountryException (too short)")
        void tooShort_rejected() {
            assertThatThrownBy(() -> new Country("ES"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 3 throws InvalidCountryException (too long)")
        void tooLong_rejected() {
            assertThatThrownBy(() -> new Country("ESPA"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("non-alphanumeric character throws InvalidCountryException")
        void nonAlphanumeric_rejected() {
            assertThatThrownBy(() -> new Country("ES!"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> new Country("E-P"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @ParameterizedTest(name = "whitespace-only input {0} is trimmed to empty then rejected")
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("whitespace-only strings throw InvalidCountryException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> new Country(input))
                    .isInstanceOf(InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("equality semantics")
    class Equality {

        @Test
        @DisplayName("two Country instances with the same canonical form are equal")
        void sameCanonicalForm_equal() {
            assertThat(new Country("ESP")).isEqualTo(new Country("ESP"));
            assertThat(new Country("ESP")).isEqualTo(new Country("esp"));
            assertThat(new Country("ESP")).isEqualTo(new Country("  ESP  "));
            assertThat(new Country("ESP").hashCode()).isEqualTo(new Country("esp").hashCode());
        }
    }
}
