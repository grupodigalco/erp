package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("VatNumber value object")
class VatNumberTest {

    @Nested
    @DisplayName("carrier contract (post-ADR-006)")
    class CarrierContract {

        @Test
        @DisplayName("any non-null (Country, value) pair is carried silently — no regex check")
        void of_anyNonNullPair_carriesSilently() {
            VatNumber vat = VatNumber.create(new Country("ES"), "not-a-vat");
            assertThat(vat.country()).isEqualTo(new Country("ES"));
            assertThat(vat.value()).isEqualTo("not-a-vat");
        }

        @Test
        @DisplayName("an empty string is a valid value (no format validation)")
        void of_emptyString_carried() {
            VatNumber vat = VatNumber.create(new Country("ES"), "");
            assertThat(vat.value()).isEqualTo("");
        }

        @Test
        @DisplayName("Two VatNumber instances with the same country and value are equal (record semantics)")
        void equality_byComponents() {
            VatNumber a = VatNumber.create(new Country("ES"), "12345678E");
            VatNumber b = VatNumber.create(new Country("ES"), "12345678E");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("null inputs")
    class NullInputs {

        @Test
        @DisplayName("null country throws InvalidVatNumberException")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> VatNumber.create(null, "123456789"))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("null value throws InvalidVatNumberException")
        void nullValue_rejected() {
            assertThatThrownBy(() -> VatNumber.create(new Country("ES"), null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("null country and null value throws InvalidVatNumberException")
        void bothNull_rejected() {
            assertThatThrownBy(() -> VatNumber.create(null, null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new VatNumber(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new VatNumber(null, \"...\") succeeds — null country is allowed in bypass")
        void acceptsNullCountry() {
            VatNumber v = new VatNumber(null, "12345678E");
            assertThat(v.country()).isNull();
            assertThat(v.value()).isEqualTo("12345678E");
        }

        @Test
        @DisplayName("new VatNumber(country, null) succeeds — null value is allowed in bypass")
        void acceptsNullValue() {
            VatNumber v = new VatNumber(new Country("ES"), null);
            assertThat(v.country()).isEqualTo(new Country("ES"));
            assertThat(v.value()).isNull();
        }

        @Test
        @DisplayName("new VatNumber(null, null) succeeds — both nulls is allowed in bypass")
        void acceptsBothNull() {
            VatNumber v = new VatNumber(null, null);
            assertThat(v.country()).isNull();
            assertThat(v.value()).isNull();
        }
    }
}