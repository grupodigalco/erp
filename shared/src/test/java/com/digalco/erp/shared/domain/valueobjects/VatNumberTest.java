package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link VatNumber} (post-ADR-006 §1.4 + ADR-011):
 * <ul>
 *   <li>{@code VatNumber.create(code, value)} accepts any non-null
 *       {@code (CountryCode, String)} pair — no regex check (Wingest is
 *       the authoritative gatekeeper for VAT validity).</li>
 *   <li>Null inputs are the only failure mode.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT validate.
 *       See ADR-007.</li>
 * </ul>
 */
@DisplayName("VatNumber carrier value object")
class VatNumberTest {

    @Nested
    @DisplayName("carrier contract (post-ADR-006 + ADR-011)")
    class CarrierContract {

        @Test
        @DisplayName("any non-null (CountryCode, value) pair is carried silently — no regex check")
        void create_carriesSilently() {
            VatNumber vat = VatNumber.create(new CountryCode("ES"), "not-a-vat");
            assertThat(vat.code()).isEqualTo(new CountryCode("ES"));
            assertThat(vat.value()).isEqualTo("not-a-vat");
        }

        @Test
        @DisplayName("an empty string is a valid value (no format validation)")
        void create_emptyString_carried() {
            VatNumber vat = VatNumber.create(new CountryCode("ES"), "");
            assertThat(vat.value()).isEqualTo("");
        }

        @Test
        @DisplayName("two VatNumber instances with the same code+value are equal (record semantics)")
        void equality_byComponents() {
            VatNumber a = VatNumber.create(new CountryCode("ES"), "12345678E");
            VatNumber b = VatNumber.create(new CountryCode("ES"), "12345678E");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("null inputs")
    class NullInputs {

        @Test
        @DisplayName("null CountryCode throws InvalidVatNumberException")
        void nullCode_rejected() {
            assertThatThrownBy(() -> VatNumber.create(null, "123456789"))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("null value throws InvalidVatNumberException")
        void nullValue_rejected() {
            assertThatThrownBy(() -> VatNumber.create(new CountryCode("ES"), null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("null CountryCode and null value throws InvalidVatNumberException")
        void bothNull_rejected() {
            assertThatThrownBy(() -> VatNumber.create(null, null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new VatNumber(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new VatNumber(null, value) succeeds — null code allowed in bypass")
        void bypass_nullCode() {
            VatNumber v = new VatNumber(null, "12345678E");
            assertThat(v.code()).isNull();
            assertThat(v.value()).isEqualTo("12345678E");
        }

        @Test
        @DisplayName("new VatNumber(code, null) succeeds — null value allowed in bypass")
        void bypass_nullValue() {
            VatNumber v = new VatNumber(new CountryCode("ES"), null);
            assertThat(v.code()).isEqualTo(new CountryCode("ES"));
            assertThat(v.value()).isNull();
        }

        @Test
        @DisplayName("new VatNumber(null, null) succeeds — both nulls allowed in bypass")
        void bypass_bothNull() {
            VatNumber v = new VatNumber(null, null);
            assertThat(v.code()).isNull();
            assertThat(v.value()).isNull();
        }
    }
}