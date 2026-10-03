package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link Country}:
 * <ul>
 *   <li>{@code Country.create(code, name)} validates the inner
 *       {@link CountryCode} (alpha-2) and rejects a {@code null} / blank
 *       {@code name} (throws {@link InvalidNameException}).</li>
 *   <li>{@code Country.create(code, name)} accepts two String primitives;
 *       {@code Country.create(CountryCode, String)} accepts a pre-built
 *       code.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT validate
 *       {@code name}. See ADR-007.</li>
 * </ul>
 */
@DisplayName("Country composite value object")
class CountryTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("Country.create(\"ES\", \"España\") accepted")
        void create_codeStringNameString_accepted() {
            Country c = Country.create("ES", "España");
            assertThat(c.code().value()).isEqualTo("ES");
            assertThat(c.name()).isEqualTo("España");
        }

        @Test
        @DisplayName("Country.create(CountryCode, name) accepted")
        void create_codeCodeNameString_accepted() {
            Country c = Country.create(new CountryCode("ES"), "España");
            assertThat(c.code()).isEqualTo(new CountryCode("ES"));
            assertThat(c.name()).isEqualTo("España");
        }

        @Test
        @DisplayName("lower-case code is auto-uppercased inside CountryCode")
        void autoUpperCased_insideCountry() {
            assertThat(Country.create("es", "España").code().value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("two Country instances with the same code+name are equal")
        void sameFields_equal() {
            Country a = Country.create("ES", "España");
            Country b = Country.create(new CountryCode("ES"), "España");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations — code")
    class CodeInvariantViolations {

        @Test
        @DisplayName("null code throws InvalidCountryException")
        void nullCode_throws() {
            assertThatThrownBy(() -> Country.create((String) null, "España"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @ParameterizedTest(name = "malformed code \"{0}\" throws InvalidCountryException")
        @ValueSource(strings = {"E", "ESPA", "ESP", "808", "ES1", "2A4", "ES!"})
        void malformedCode_throws(String candidate) {
            assertThatThrownBy(() -> Country.create(candidate, "España"))
                    .isInstanceOf(InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("create invariant violations — name")
    class NameInvariantViolations {

        @Test
        @DisplayName("null name throws InvalidNameException(\"country.name\")")
        void nullName_throws() {
            assertThatThrownBy(() -> Country.create("ES", null))
                    .isInstanceOf(InvalidNameException.class)
                    .hasFieldOrPropertyWithValue("fieldName", "country.name");
        }

        @ParameterizedTest(name = "blank name \"{0}\" throws InvalidNameException")
        @ValueSource(strings = {"", "   ", "\t"})
        void blankName_throws(String name) {
            assertThatThrownBy(() -> Country.create("ES", name))
                    .isInstanceOf(InvalidNameException.class)
                    .hasFieldOrPropertyWithValue("fieldName", "country.name");
        }

        @Test
        @DisplayName("null name rejected even with pre-built CountryCode")
        void nullName_throws_withPrebuiltCountryCode() {
            assertThatThrownBy(() -> Country.create(new CountryCode("ES"), null))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new Country(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Country(null, null) succeeds — both fields null verbatim")
        void bypass_nullBoth() {
            Country c = new Country(null, null);
            assertThat(c.code()).isNull();
            assertThat(c.name()).isNull();
        }

        @Test
        @DisplayName("new Country accepts malformed code AND blank name verbatim")
        void bypass_acceptsMalformedShape() {
            Country c = new Country(new CountryCode("ES"), "");
            assertThat(c.name()).isEqualTo("");
        }

        @Test
        @DisplayName("record equality requires both fields to match")
        void recordEquality() {
            Country a = new Country(new CountryCode("ES"), "España");
            Country b = new Country(new CountryCode("ES"), "España");
            Country c = new Country(new CountryCode("ES"), "Spain");
            assertThat(a).isEqualTo(b);
            assertThat(a).isNotEqualTo(c);
        }
    }
}