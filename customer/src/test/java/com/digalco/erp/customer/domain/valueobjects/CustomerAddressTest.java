package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.Apartment;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.Floor;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.StreetName;
import com.digalco.erp.shared.domain.valueobjects.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.StreetType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomerAddress}.
 * <p>
 * Validates that:
 * <ul>
 *   <li>A well-formed ISO-2 country code (case-insensitive on input) is
 *       accepted and stored upper-cased.</li>
 *   <li>A previously unsupported ISO-2 code (e.g. {@code "IT"} — the
 *       case-study country that motivated ADR-006) is now accepted
 *       cleanly: the {@link Country} compact constructor trims + upper-cases
 *       and the {@code CustomerAddress.create(...)} factory stores the result
 *       as a {@code Country} value object.</li>
 *   <li>A malformed country (length != 2, non-letter characters, null)
 *       raises {@link InvalidCountryException} — a {@code DomainException}
 *       that the use-case boundary already translates to HTTP 422. The
 *       previous closed-enum {@code CountryCode.valueOf} path that escaped
 *       as HTTP 500 is removed (ADR-006 §1.1).</li>
 *   <li>The mandatory sub-VOs ({@link StreetName}, {@link City},
 *       {@link PostalCode}) reject {@code null} and blank strings with
 *       {@link InvalidNameException} (carrying the offending field
 *       name).</li>
 *   <li>The optional sub-VOs ({@link StreetType}, {@link StreetNumber},
 *       {@link Floor}, {@link Apartment}) accept {@code null} and blank
 *       strings verbatim.</li>
 *   <li>A {@code null} {@code addressCountryCode} raises
 *       {@link InvalidCustomerException} (preserving the original
 *       aggregate-level rejection path).</li>
 * </ul>
 */
@DisplayName("CustomerAddress composite VO")
class CustomerAddressTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("'ES' (already upper-case) is accepted and stored upper-cased")
        void upperCase_accepted() {
            CustomerAddress a = CustomerAddress.create(
                    "CL", "Río Condomiñas", "6", "4º", "E",
                    "A Coruña", "15010", "ES");
            assertThat(a.countryCode()).isEqualTo(new Country("ES"));
        }

        @Test
        @DisplayName("'es' (lower-case input) is upper-cased before lookup")
        void lowerCase_upperCased() {
            CustomerAddress a = CustomerAddress.create(
                    "CL", "Río Condomiñas", "6", null, null,
                    "A Coruña", "15010", "es");
            assertThat(a.countryCode()).isEqualTo(new Country("ES"));
        }

        @Test
        @DisplayName("'pT' (mixed-case input) is upper-cased before lookup")
        void mixedCase_upperCased() {
            CustomerAddress a = CustomerAddress.create(
                    "CL", "Río", "1", null, null,
                    "Porto", "4000-001", "pT");
            assertThat(a.countryCode()).isEqualTo(new Country("PT"));
        }

        @Test
        @DisplayName("'IT' (previously unsupported alpha-2) is accepted — the ADR-006 case study")
        void itAddress_accepted() {
            CustomerAddress a = CustomerAddress.create(
                    "VIA", "Condotti", "1", null, null,
                    "Roma", "00100", "IT");
            assertThat(a.countryCode()).isEqualTo(new Country("IT"));
        }

        @Test
        @DisplayName("every required field is preserved wrapped in its VO")
        void preservesAllComponents() {
            CustomerAddress a = CustomerAddress.create(
                    "PZ", "Mayor", "12", "1º", "A",
                    "Madrid", "28013", "ES");
            assertThat(a.streetType()).isEqualTo(StreetType.create("PZ"));
            assertThat(a.streetName()).isEqualTo(StreetName.create("Mayor"));
            assertThat(a.streetNumber()).isEqualTo(StreetNumber.create("12"));
            assertThat(a.floor()).isEqualTo(Floor.create("1º"));
            assertThat(a.apartment()).isEqualTo(Apartment.create("A"));
            assertThat(a.city()).isEqualTo(City.create("Madrid"));
            assertThat(a.postalCode()).isEqualTo(PostalCode.create("28013"));
            assertThat(a.countryCode()).isEqualTo(new Country("ES"));
        }

        @Test
        @DisplayName("optional fields accept null")
        void optionals_acceptNull() {
            CustomerAddress a = CustomerAddress.create(
                    null, "Mayor", null, null, null,
                    "Madrid", "28013", "ES");
            assertThat(a.streetType()).isNull();
            assertThat(a.streetNumber()).isNull();
            assertThat(a.floor()).isNull();
            assertThat(a.apartment()).isNull();
        }

        @Test
        @DisplayName("optional fields accept blank strings verbatim")
        void optionals_acceptBlank() {
            CustomerAddress a = CustomerAddress.create(
                    "", "Mayor", "   ", "\t", "\n",
                    "Madrid", "28013", "ES");
            assertThat(a.streetType().value()).isEqualTo("");
            assertThat(a.streetNumber().value()).isEqualTo("   ");
            assertThat(a.floor().value()).isEqualTo("\t");
            assertThat(a.apartment().value()).isEqualTo("\n");
        }
    }

    @Nested
    @DisplayName("invalid country code")
    class InvalidCountry {

        @Test
        @DisplayName("malformed country ('ITA' / 'X' / 'E!') raises InvalidCountryException")
        void malformedCountry_throwsInvalidCountry() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "x", "1", null, null, "y", "1", "ITA"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "x", "1", null, null, "y", "1", "X"))
                    .isInstanceOf(InvalidCountryException.class);
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "x", "1", null, null, "y", "1", "E!"))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("blank country ('  ') is rejected by Country's alpha-2 invariant")
        void blankCountry_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "x", "1", null, null, "y", "1", "  "))
                    .isInstanceOf(InvalidCountryException.class);
        }
    }

    @Nested
    @DisplayName("mandatory sub-VO rejection")
    class MandatoryComponents {

        @Test
        @DisplayName("null streetName → InvalidNameException(fieldName=\"streetName\")")
        void nullStreetName_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", null, "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("streetName"));
        }

        @Test
        @DisplayName("null city → InvalidNameException(fieldName=\"city\")")
        void nullCity_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "Río", "6", null, null,
                    null, "15010", "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("city"));
        }

        @Test
        @DisplayName("null postalCode → InvalidNameException(fieldName=\"postalCode\")")
        void nullPostalCode_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "Río", "6", null, null,
                    "A Coruña", null, "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("postalCode"));
        }

        @ParameterizedTest(name = "blank streetName → rejected ({0})")
        @ValueSource(strings = {"", "   "})
        @DisplayName("blank streetName → InvalidNameException(fieldName=\"streetName\")")
        void blankStreetName_rejected(String candidate) {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", candidate, "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("streetName"));
        }

        @ParameterizedTest(name = "blank city → rejected ({0})")
        @ValueSource(strings = {"", "   "})
        @DisplayName("blank city → InvalidNameException(fieldName=\"city\")")
        void blankCity_rejected(String candidate) {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "Río", "6", null, null,
                    candidate, "15010", "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("city"));
        }

        @ParameterizedTest(name = "blank postalCode → rejected ({0})")
        @ValueSource(strings = {"", "   "})
        @DisplayName("blank postalCode → InvalidNameException(fieldName=\"postalCode\")")
        void blankPostalCode_rejected(String candidate) {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "Río", "6", null, null,
                    "A Coruña", candidate, "ES"))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("postalCode"));
        }
    }

    @Nested
    @DisplayName("addressCountryCode null rejection (aggregate-level path)")
    class NullAddressCountryCode {

        @Test
        @DisplayName("null addressCountryCode → InvalidCustomerException(addressCountryCode)")
        void nullAddressCountryCode_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", "Río", "6", null, null,
                    "A Coruña", "15010", null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("addressCountryCode"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerAddress(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerAddress accepts null sub-VOs verbatim — Entity → Domain bypass")
        void acceptsNullSubVOs() {
            CustomerAddress a = new CustomerAddress(null, null, null, null, null, null, null, null);
            assertThat(a.streetType()).isNull();
            assertThat(a.streetName()).isNull();
            assertThat(a.streetNumber()).isNull();
            assertThat(a.floor()).isNull();
            assertThat(a.apartment()).isNull();
            assertThat(a.city()).isNull();
            assertThat(a.postalCode()).isNull();
            assertThat(a.countryCode()).isNull();
        }

        @Test
        @DisplayName("new CustomerAddress accepts blank mandatory sub-VOs (legacy row with blank city)")
        void acceptsBlankMandatorySubVOs() {
            CustomerAddress a = new CustomerAddress(
                    new StreetType(null), new StreetName("Main"),
                    new StreetNumber(null), new Floor(null), new Apartment(null),
                    new City(""), new PostalCode(null), new Country(null));
            assertThat(a.streetName().value()).isEqualTo("Main");
            assertThat(a.city().value()).isEmpty();
            assertThat(a.countryCode().code()).isNull();
        }

        @Test
        @DisplayName("new CustomerAddress preserves country verbatim — no trim, no upper-case")
        void preservesCountryVerbatim() {
            CustomerAddress a = new CustomerAddress(
                    null, new StreetName("X"), null, null, null,
                    new City("X"), new PostalCode("1"), new Country("es"));
            assertThat(a.countryCode().code()).isEqualTo("es");
        }
    }
}
