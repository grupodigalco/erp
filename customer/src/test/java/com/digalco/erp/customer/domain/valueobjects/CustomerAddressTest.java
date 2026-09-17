package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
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
 *   <li>An unsupported code (e.g. {@code "FR"}) is wrapped into
 *       {@link InvalidCustomerException} with {@code fieldName =
 *       "addressCountryCode"} — never leaks the framework's
 *       {@link IllegalArgumentException} past the domain boundary.</li>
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
            CustomerAddress a = CustomerAddress.of(
                    "CL", "Río Condomiñas", "6", "4º", "E",
                    "A Coruña", "15010", "ES");
            assertThat(a.countryCode()).isEqualTo(CountryCode.ES);
        }

        @Test
        @DisplayName("'es' (lower-case input) is upper-cased before lookup")
        void lowerCase_upperCased() {
            CustomerAddress a = CustomerAddress.of(
                    "CL", "Río Condomiñas", "6", null, null,
                    "A Coruña", "15010", "es");
            assertThat(a.countryCode()).isEqualTo(CountryCode.ES);
        }

        @Test
        @DisplayName("'pT' (mixed-case input) is upper-cased before lookup")
        void mixedCase_upperCased() {
            CustomerAddress a = CustomerAddress.of(
                    "CL", "Río", "1", null, null,
                    "Porto", "4000-001", "pT");
            assertThat(a.countryCode()).isEqualTo(CountryCode.PT);
        }

        @Test
        @DisplayName("every required field is preserved")
        void preservesAllComponents() {
            CustomerAddress a = CustomerAddress.of(
                    "PZ", "Mayor", "12", "1º", "A",
                    "Madrid", "28013", "ES");
            assertThat(a.streetType()).isEqualTo("PZ");
            assertThat(a.streetName()).isEqualTo("Mayor");
            assertThat(a.streetNumber()).isEqualTo("12");
            assertThat(a.floor()).isEqualTo("1º");
            assertThat(a.apartment()).isEqualTo("A");
            assertThat(a.city()).isEqualTo("Madrid");
            assertThat(a.postalCode()).isEqualTo("28013");
            assertThat(a.countryCode()).isEqualTo(CountryCode.ES);
        }
    }

    @Nested
    @DisplayName("invalid country code")
    class InvalidCountry {

        @Test
        @DisplayName("'FR' (not in CountryCode) is wrapped as InvalidCustomerException")
        void unsupportedCountry_wrappedAsInvalidCustomer() {
            assertThatThrownBy(() -> CustomerAddress.of(
                    "CL", "Rue", "1", null, null,
                    "Paris", "75001", "FR"))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("addressCountryCode"));
        }

        @Test
        @DisplayName("the IllegalArgumentException from CountryCode.valueOf does NOT leak")
        void illegalArgumentException_doesNotLeak() {
            // If this assertion fails, the framework exception escaped
            // the domain boundary — a hard violation of the layering rule.
            try {
                CustomerAddress.of("CL", "x", "1", null, null,
                        "y", "1", "ZZ");
            } catch (InvalidCustomerException expected) {
                assertThat(expected).isNotNull();
                return;
            } catch (IllegalArgumentException leaked) {
                throw new AssertionError(
                        "CountryCode.valueOf's IllegalArgumentException leaked "
                                + "past the domain boundary", leaked);
            }
            throw new AssertionError("expected InvalidCustomerException but no exception was thrown");
        }
    }

    @Nested
    @DisplayName("null-component rejection")
    class NullComponents {

        @Test
        @DisplayName("null streetName → InvalidCustomerException(streetName)")
        void nullStreetName_rejected() {
            assertThatThrownBy(() -> CustomerAddress.of(
                    "CL", null, "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("streetName"));
        }

        @Test
        @DisplayName("null streetType → InvalidCustomerException(streetType)")
        void nullStreetType_rejected() {
            assertThatThrownBy(() -> CustomerAddress.of(
                    null, "Río", "6", null, null,
                    "A Coruña", "15010", "ES"))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("streetType"));
        }

        @Test
        @DisplayName("null addressCountryCode → InvalidCustomerException(addressCountryCode)")
        void nullAddressCountryCode_rejected() {
            assertThatThrownBy(() -> CustomerAddress.of(
                    "CL", "Río", "6", null, null,
                    "A Coruña", "15010", null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("addressCountryCode"));
        }
    }
}