package com.digalco.erp.shared.domain.valueobjects.geography;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CountryCode value object")
class CountryCodeTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("upper-case alpha-2 is accepted verbatim")
        void upperAlpha2_accepted() {
            assertThat(CountryCode.create("ES").value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("lower-case alpha-2 is auto-uppercased")
        void alpha2LowerCase_autoUpperCased() {
            assertThat(CountryCode.create("es").value()).isEqualTo("ES");
            assertThat(CountryCode.create("Es").value()).isEqualTo("ES");
            assertThat(CountryCode.create("eS").value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("padded alpha-2 is trimmed on construction")
        void padded_trimmed() {
            assertThat(CountryCode.create("  ES  ").value()).isEqualTo("ES");
            assertThat(CountryCode.create("ES ").value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("two CountryCode.create instances with the same canonical form are equal")
        void sameCanonicalForm_equal() {
            assertThat(CountryCode.create("ES")).isEqualTo(CountryCode.create("ES"));
            assertThat(CountryCode.create("ES")).isEqualTo(CountryCode.create("es"));
            assertThat(CountryCode.create("ES")).isEqualTo(CountryCode.create("  ES  "));
            assertThat(CountryCode.create("ES").hashCode()).isEqualTo(CountryCode.create("es").hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("null throws InvalidCountryException")
        void null_rejected() {
            assertThatThrownBy(() -> CountryCode.create(null))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 2 throws InvalidCountryException (too short)")
        void tooShort_rejected() {
            assertThatThrownBy(() -> CountryCode.create("E"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("length != 2 throws InvalidCountryException (too long)")
        void tooLong_rejected() {
            assertThatThrownBy(() -> CountryCode.create("ESPA"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CountryCode.create("ESP"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("numeric code throws InvalidCountryException")
        void numericCode_rejected() {
            assertThatThrownBy(() -> CountryCode.create("808"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CountryCode.create("ES1"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CountryCode.create("2A4"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("non-letter character throws InvalidCountryException")
        void nonAlphanumeric_rejected() {
            assertThatThrownBy(() -> CountryCode.create("ES!"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CountryCode.create("E!"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @ParameterizedTest(name = "whitespace-only input {0} is trimmed to empty then rejected")
        @ValueSource(strings = {"   ", "\t", "\n", ""})
        @DisplayName("whitespace-only or empty strings throw InvalidCountryException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> CountryCode.create(input))
                    .isInstanceOf(InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new CountryCode(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CountryCode(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new CountryCode(null).value()).isNull();
        }

        @Test
        @DisplayName("new CountryCode preserves verbatim — no trim, no upper-case")
        void preservesVerbatim() {
            assertThat(new CountryCode("es").value()).isEqualTo("es");
            assertThat(new CountryCode("Es").value()).isEqualTo("Es");
            assertThat(new CountryCode("  ES  ").value()).isEqualTo("  ES  ");
            assertThat(new CountryCode("ES ").value()).isEqualTo("ES ");
        }

        @ParameterizedTest(name = "new CountryCode(\"{0}\") accepts malformed shape verbatim")
        @ValueSource(strings = {"E", "ESPA", "ESP", "808", "ES1", "2A4", "ES!", "E!"})
        void acceptsMalformedVerbatim(String candidate) {
            assertThat(new CountryCode(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("new CountryCode(\"ES\") and new CountryCode(\"es\") are NOT equal (bypass is verbatim, no normalisation)")
        void differentCasingNotEqual() {
            assertThat(new CountryCode("ES")).isNotEqualTo(new CountryCode("es"));
        }
    }

    @Nested
    @DisplayName("named constant (SPAIN)")
    class SpainConstant {

        @Test
        @DisplayName("CountryCode.SPAIN.value() pins the Spain alpha-2 ISO 3166-1 code")
        void spain_value_is_ES() {
            assertThat(CountryCode.SPAIN.value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("CountryCode.SPAIN is equal to CountryCode.create(\"ES\") (same canonical form)")
        void spain_equals_create_ES() {
            assertThat(CountryCode.SPAIN).isEqualTo(CountryCode.create("ES"));
        }
    }

    @Nested
    @DisplayName("named constant (PORTUGAL)")
    class PortugalConstant {

        @Test
        @DisplayName("CountryCode.PORTUGAL.value() pins the Portugal alpha-2 ISO 3166-1 code")
        void portugal_value_is_PT() {
            assertThat(CountryCode.PORTUGAL.value()).isEqualTo("PT");
        }

        @Test
        @DisplayName("CountryCode.PORTUGAL is equal to CountryCode.create(\"PT\") (same canonical form)")
        void portugal_equals_create_PT() {
            assertThat(CountryCode.PORTUGAL).isEqualTo(CountryCode.create("PT"));
        }
    }
}