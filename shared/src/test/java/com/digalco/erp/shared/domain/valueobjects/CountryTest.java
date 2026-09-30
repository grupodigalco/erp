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
 *   <li>{@code Country.create(code)} accepts non-null, trims,
 *       upper-cases, and requires length exactly {@code 2} matching
 *       {@code [A-Z]{2}}.</li>
 *   <li>Numeric codes (e.g. {@code "808"}) and three-letter codes
 *       (e.g. {@code "ESP"}) are NOT accepted via {@code create()}.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT trim,
 *       does NOT upper-case, does NOT validate. See ADR-007.</li>
 * </ul>
 */
@DisplayName("Country value object")
class CountryTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("upper-case alpha-2 is accepted verbatim")
        void upperAlpha2_accepted() {
            assertThat(Country.create("ES").code()).isEqualTo("ES");
        }

        @Test
        @DisplayName("lower-case alpha-2 is auto-uppercased")
        void alpha2LowerCase_autoUpperCased() {
            assertThat(Country.create("es").code()).isEqualTo("ES");
            assertThat(Country.create("Es").code()).isEqualTo("ES");
            assertThat(Country.create("eS").code()).isEqualTo("ES");
        }

        @Test
        @DisplayName("padded alpha-2 is trimmed on construction")
        void padded_trimmed() {
            assertThat(Country.create("  ES  ").code()).isEqualTo("ES");
            assertThat(Country.create("ES ").code()).isEqualTo("ES");
        }

        @Test
        @DisplayName("two Country.create instances with the same canonical form are equal")
        void sameCanonicalForm_equal() {
            assertThat(Country.create("ES")).isEqualTo(Country.create("ES"));
            assertThat(Country.create("ES")).isEqualTo(Country.create("es"));
            assertThat(Country.create("ES")).isEqualTo(Country.create("  ES  "));
            assertThat(Country.create("ES").hashCode()).isEqualTo(Country.create("es").hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("null throws InvalidCountryException")
        void null_rejected() {
            assertThatThrownBy(() -> Country.create(null))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 2 throws InvalidCountryException (too short)")
        void tooShort_rejected() {
            assertThatThrownBy(() -> Country.create("E"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 2 throws InvalidCountryException (too long)")
        void tooLong_rejected() {
            assertThatThrownBy(() -> Country.create("ESPA"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("three-letter alpha-3 throws InvalidCountryException (post-ADR-006)")
        void alpha3_rejected_threeLetters() {
            assertThatThrownBy(() -> Country.create("ESP"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("numeric code throws InvalidCountryException (no longer accepted)")
        void numericCode_rejected() {
            assertThatThrownBy(() -> Country.create("808"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> Country.create("ES1"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> Country.create("2A4"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("non-letter character throws InvalidCountryException")
        void nonAlphanumeric_rejected() {
            assertThatThrownBy(() -> Country.create("ES!"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> Country.create("E!"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @ParameterizedTest(name = "whitespace-only input {0} is trimmed to empty then rejected")
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("whitespace-only strings throw InvalidCountryException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> Country.create(input))
                    .isInstanceOf(InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new Country(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Country(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new Country(null).code()).isNull();
        }

        @Test
        @DisplayName("new Country preserves verbatim — no trim, no upper-case")
        void preservesVerbatim() {
            assertThat(new Country("es").code()).isEqualTo("es");
            assertThat(new Country("Es").code()).isEqualTo("Es");
            assertThat(new Country("  ES  ").code()).isEqualTo("  ES  ");
            assertThat(new Country("ES ").code()).isEqualTo("ES ");
        }

        @ParameterizedTest(name = "new Country(\"{0}\") accepts malformed shape verbatim")
        @ValueSource(strings = {"E", "ESPA", "ESP", "808", "ES1", "2A4", "ES!", "E!"})
        void acceptsMalformedVerbatim(String candidate) {
            assertThat(new Country(candidate).code()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("new Country(\"ES\") and new Country(\"es\") are NOT equal (bypass is verbatim, no normalisation)")
        void differentCasingNotEqual() {
            assertThat(new Country("ES")).isNotEqualTo(new Country("es"));
        }
    }
}