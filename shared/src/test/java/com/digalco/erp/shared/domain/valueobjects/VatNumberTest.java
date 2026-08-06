package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("VatNumber value object")
class VatNumberTest {

    @Nested
    @DisplayName("Spain (ES)")
    class Spain {

        @ParameterizedTest(name = "valid Spanish NIF/CIF/NIE: {0}")
        @ValueSource(strings = {
                "12345678E", // NIF: 8 digits + letter
                "A12345678", // CIF: letter + 8 digits
                "A1234567B"  // NIE: letter + 7 digits + letter
        })
        @DisplayName("Spanish valid formats (NIF, CIF, NIE) are accepted")
        void spanishValid_accepted(String input) {
            VatNumber vat = VatNumber.of(CountryCode.ES, input);
            assertThat(vat.country()).isEqualTo(CountryCode.ES);
            assertThat(vat.value()).isEqualTo(input);
        }

        @Test
        @DisplayName("Spanish lowercase letters are accepted (regex is case-insensitive)")
        void spanishLowercase_accepted() {
            VatNumber vat = VatNumber.of(CountryCode.ES, "a1234567b");
            assertThat(vat.value()).isEqualTo("a1234567b");
        }

        @ParameterizedTest(name = "malformed Spanish VAT: {0}")
        @ValueSource(strings = {
                "X1",
                "12345678",  // missing letter
                "123456789", // 9 digits, wrong
                "AB1234567", // missing trailing letter
                "1",         // too short
                "12345678EEXTRA" // trailing junk
        })
        @DisplayName("Spanish malformed VAT throws InvalidVatNumberException")
        void spanishMalformed_rejected(String input) {
            assertThatThrownBy(() -> VatNumber.of(CountryCode.ES, input))
                    .isInstanceOf(InvalidVatNumberException.class);
        }
    }

    @Nested
    @DisplayName("Portugal (PT)")
    class Portugal {

        @Test
        @DisplayName("Portuguese 9-digit VAT is accepted")
        void portuguese9digit_accepted() {
            VatNumber vat = VatNumber.of(CountryCode.PT, "123456789");
            assertThat(vat.country()).isEqualTo(CountryCode.PT);
            assertThat(vat.value()).isEqualTo("123456789");
        }

        @ParameterizedTest(name = "Portuguese 8-digit VAT: {0}")
        @ValueSource(strings = {"12345678", "1234567890"})
        @DisplayName("Portuguese 8 or 10 digit VAT is rejected")
        void portuguese8digit_rejected(String input) {
            assertThatThrownBy(() -> VatNumber.of(CountryCode.PT, input))
                    .isInstanceOf(InvalidVatNumberException.class);
        }
    }

    @Nested
    @DisplayName("null inputs")
    class NullInputs {

        @Test
        @DisplayName("null country throws InvalidVatNumberException")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> VatNumber.of(null, "123456789"))
                    .isInstanceOf(InvalidVatNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidVatNumberException) ex).country())
                            .isNull());
        }

        @Test
        @DisplayName("null value throws InvalidVatNumberException")
        void nullValue_rejected() {
            assertThatThrownBy(() -> VatNumber.of(CountryCode.ES, null))
                    .isInstanceOf(InvalidVatNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidVatNumberException) ex).value())
                            .isNull());
        }

        @Test
        @DisplayName("null country and null value throws InvalidVatNumberException")
        void bothNull_rejected() {
            assertThatThrownBy(() -> VatNumber.of(null, null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }
    }

    @Nested
    @DisplayName("country extensibility")
    class Extensibility {

        @Test
        @DisplayName("CountryCode currently exposes ES and PT")
        void countryCode_exposesEsPt() {
            assertThat(CountryCode.values())
                    .containsExactly(CountryCode.ES, CountryCode.PT);
        }
    }

    @Test
    @DisplayName("Two VatNumber instances with the same country and value are equal (record semantics)")
    void equality_byComponents() {
        VatNumber a = VatNumber.of(CountryCode.ES, "12345678E");
        VatNumber b = VatNumber.of(CountryCode.ES, "12345678E");
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }
}
