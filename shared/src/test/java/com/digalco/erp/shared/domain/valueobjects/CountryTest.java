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
 * Invariants pinned by {@link Country} (design §4.2 / §4.5, post-ADR-006):
 * <ul>
 *   <li>{@code code} is non-null.</li>
 *   <li>After trim and upper-case, length is exactly {@code 2} (ISO 3166-1 alpha-2).</li>
 *   <li>Value matches {@code [A-Z]{2}} after upper-case. Numeric codes (e.g. {@code "808"})
 *       and three-letter codes (e.g. {@code "ESP"}) are NOT accepted (ADR-006 §2).</li>
 *   <li>Construction auto-upper-cases — domain never has to think about casing.</li>
 * </ul>
 */
@DisplayName("Country value object")
class CountryTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("upper-case alpha-2 is accepted verbatim")
        void upperAlpha2_accepted() {
            Country country = new Country("ES");
            assertThat(country.code()).isEqualTo("ES");
        }

        @Test
        @DisplayName("lower-case alpha-2 is auto-uppercased")
        void alpha2LowerCase_autoUpperCased() {
            assertThat(new Country("es").code()).isEqualTo("ES");
            assertThat(new Country("Es").code()).isEqualTo("ES");
            assertThat(new Country("eS").code()).isEqualTo("ES");
        }

        @Test
        @DisplayName("padded alpha-2 is trimmed on construction")
        void padded_trimmed() {
            assertThat(new Country("  ES  ").code()).isEqualTo("ES");
            assertThat(new Country("ES ").code()).isEqualTo("ES");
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
        @DisplayName("length != 2 throws InvalidCountryException (too short)")
        void tooShort_rejected() {
            assertThatThrownBy(() -> new Country("E"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 2 throws InvalidCountryException (too long)")
        void tooLong_rejected() {
            assertThatThrownBy(() -> new Country("ESPA"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("three-letter alpha-3 throws InvalidCountryException (post-ADR-006)")
        void alpha3_rejected_threeLetters() {
            // The archived alpha-3 invariant accepted "ESP". Post-ADR-006 this is rejected.
            assertThatThrownBy(() -> new Country("ESP"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("numeric code throws InvalidCountryException (no longer accepted)")
        void numericCode_rejected() {
            // The archived alpha-3 invariant accepted "808" as an ISO 3166-1 numeric code.
            // Post-ADR-006 numeric codes are rejected (alpha-2 letters only).
            assertThatThrownBy(() -> new Country("808"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> new Country("ES1"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> new Country("2A4"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("non-letter character throws InvalidCountryException")
        void nonAlphanumeric_rejected() {
            assertThatThrownBy(() -> new Country("ES!"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> new Country("E!"))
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
            assertThat(new Country("ES")).isEqualTo(new Country("ES"));
            assertThat(new Country("ES")).isEqualTo(new Country("es"));
            assertThat(new Country("ES")).isEqualTo(new Country("  ES  "));
            assertThat(new Country("ES").hashCode()).isEqualTo(new Country("es").hashCode());
        }
    }
}