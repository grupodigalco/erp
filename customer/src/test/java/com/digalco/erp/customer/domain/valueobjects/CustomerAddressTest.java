package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
 *   <li>Any {@code null} required component is rejected.</li>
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
        @DisplayName("every required field is preserved")
        void preservesAllComponents() {
            CustomerAddress a = CustomerAddress.create(
                    "PZ", "Mayor", "12", "1º", "A",
                    "Madrid", "28013", "ES");
            assertThat(a.streetType()).isEqualTo("PZ");
            assertThat(a.streetName()).isEqualTo("Mayor");
            assertThat(a.streetNumber()).isEqualTo("12");
            assertThat(a.floor()).isEqualTo("1º");
            assertThat(a.apartment()).isEqualTo("A");
            assertThat(a.city()).isEqualTo("Madrid");
            assertThat(a.postalCode()).isEqualTo("28013");
            assertThat(a.countryCode()).isEqualTo(new Country("ES"));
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
    }

    @Nested
    @DisplayName("null-component rejection")
    class NullComponents {

        @Test
        @DisplayName("null streetName → InvalidCustomerException(streetName)")
        void nullStreetName_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    "CL", null, "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("streetName"));
        }

        @Test
        @DisplayName("null streetType → InvalidCustomerException(streetType)")
        void nullStreetType_rejected() {
            assertThatThrownBy(() -> CustomerAddress.create(
                    null, "Río", "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("streetType"));
        }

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
}