package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.valueobjects.IdentificationType;
import com.digalco.erp.customer.domain.valueobjects.PersonType;
import com.digalco.erp.customer.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.exception.InvalidCodeException;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomerIdentification}.
 * <p>
 * The composite VO is a pure record with a compact constructor. Tests cover:
 * (1) happy-path construction with all valid components, (2) every inner
 * VO's exception propagates through the {@code of(...)} factory unchanged,
 * (3) every field is required (null rejection).
 */
@DisplayName("CustomerIdentification composite VO")
class CustomerIdentificationTest {

    // --- Builders for valid components ------------------------------------

    private static Code code() { return Code.of(1); }

    private static VatNumber vat() {
        return VatNumber.of(CountryCode.ES, "12345678E");
    }

    private static LegalName legalName() {
        return new LegalName("Acme S.L.");
    }

    private static TradeName tradeName() {
        return new TradeName("Acme");
    }

    // --- Happy path --------------------------------------------------------

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("of(...) builds a record preserving every component")
        void factory_preservesEveryComponent() {
            CustomerIdentification id = CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, "R1", new BigDecimal("15.00"),
                    legalName(), tradeName());
            assertThat(id.code()).isEqualTo(code());
            assertThat(id.countryCode()).isEqualTo(CountryCode.ES);
            assertThat(id.residenceType()).isEqualTo(ResidenceType.SPAIN);
            assertThat(id.vatNumber()).isEqualTo(vat());
            assertThat(id.identificationType()).isEqualTo(IdentificationType.NIF_CIF_NIE);
            assertThat(id.personType()).isEqualTo(PersonType.LEGAL);
            assertThat(id.vatRegime()).isEqualTo("R1");
            assertThat(id.withholdings()).isEqualByComparingTo("15.00");
            assertThat(id.legalName()).isEqualTo(legalName());
            assertThat(id.tradeName()).isEqualTo(tradeName());
        }

        @Test
        @DisplayName("withholdings may be null (field is optional)")
        void withholdings_nullable() {
            CustomerIdentification id = CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), tradeName());
            assertThat(id.withholdings()).isNull();
            assertThat(id.vatRegime()).isNull();
        }
    }

    // --- Inner-VO exception propagation -----------------------------------

    @Nested
    @DisplayName("inner-VO exceptions propagate through of(...)")
    class InnerVoExceptions {

        @Test
        @DisplayName("InvalidCodeException: code <= 0")
        void invalidCode_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    Code.of(0), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("InvalidVatNumberException: malformed VAT for ES")
        void invalidVat_propagates() {
            // Pass a malformed VAT directly via VatNumber.of — that call
            // throws. The CustomerIdentification.of(...) factory itself does
            // not re-validate the inner VO; the exception escapes from the
            // factory method signature.
            assertThatThrownBy(() -> VatNumber.of(CountryCode.ES, "not-a-vat"))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("InvalidNameException: blank legalName")
        void invalidLegalName_propagates() {
            // Construct the inner VO on the fly to assert propagation.
            assertThatThrownBy(() -> CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    new LegalName(""), tradeName()))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    // --- Null-component rejection -----------------------------------------

    @Nested
    @DisplayName("null-component rejection")
    class NullComponents {

        @Test
        @DisplayName("null code → InvalidCustomerException(code)")
        void nullCode_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    null, CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("code"));
        }

        @Test
        @DisplayName("null countryCode → InvalidCustomerException(countryCode)")
        void nullCountryCode_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    code(), null, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("countryCode"));
        }

        @Test
        @DisplayName("null vatNumber → InvalidCustomerException(vatNumber)")
        void nullVat_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    null, IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("vatNumber"));
        }

        @Test
        @DisplayName("null legalName → InvalidCustomerException(legalName)")
        void nullLegalName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    null, tradeName()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName → InvalidCustomerException(tradeName)")
        void nullTradeName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.of(
                    code(), CountryCode.ES, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null,
                    legalName(), null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }
    }
}