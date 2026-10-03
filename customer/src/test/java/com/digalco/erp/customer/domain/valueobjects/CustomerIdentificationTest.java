package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.exception.InvalidCodeException;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.exception.InvalidGroupCodeException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import com.digalco.erp.shared.domain.exception.InvalidVatRegimeException;
import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomerIdentification}.
 * <p>
 * The composite VO is a pure record with a compact constructor. Tests cover:
 * (1) happy-path construction with all valid components, (2) every inner
 * VO's exception propagates through the {@code create(...)} factory unchanged,
 * (3) every field is required (null rejection).
 * <p>
 * Post-ADR-006: {@code VatNumber} is a transparent carrier — malformed
 * VAT strings are no longer rejected by the bridge (Datom validates
 * upstream; Wingest is the destination gate). The malformed-VAT test
 * that lived in the {@code InnerVoExceptions} nested class is therefore
 * removed; malformed values flow silently through {@code VatNumber.create(...)}.
 * <p>
 * Post-ADR-011: {@code CustomerIdentification.country} is a composite
 * {@link Country} ({@code (CountryCode, name)}); {@code VatNumber} takes a
 * {@link CountryCode}. The field rename {@code countryCode} → {@code country}
 * is mirrored in the test names.
 */
@DisplayName("CustomerIdentification composite VO")
class CustomerIdentificationTest {

    // --- Builders for valid components ------------------------------------

    private static Code code() { return Code.create(1); }

    private static Country country() { return Country.create("ES", "España"); }

    private static CountryCode countryCode() { return new CountryCode("ES"); }

    private static VatNumber vat() {
        return VatNumber.create(countryCode(), "12345678E");
    }

    private static LegalName legalName() {
        return new LegalName("Acme S.L.");
    }

    private static TradeName tradeName() {
        return new TradeName("Acme");
    }

    private static Activity activity() {
        return Activity.of(List.of("Empresa"));
    }

    // --- Happy path --------------------------------------------------------

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) builds a record preserving every component")
        void factory_preservesEveryComponent() {
            CustomerIdentification id = CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, VatRegime.of("R1"),
                    WithholdingRate.of(new BigDecimal("15.00")),
                    false,
                    legalName(), tradeName(), activity(),
                    null);
            assertThat(id.code()).isEqualTo(code());
            assertThat(id.country()).isEqualTo(country());
            assertThat(id.residenceType()).isEqualTo(ResidenceType.SPAIN);
            assertThat(id.vatNumber()).isEqualTo(vat());
            assertThat(id.identificationType()).isEqualTo(IdentificationType.NIF_CIF_NIE);
            assertThat(id.personType()).isEqualTo(PersonType.LEGAL);
            assertThat(id.vatRegime()).isEqualTo(VatRegime.of("R1"));
            assertThat(id.withholdings()).isEqualTo(WithholdingRate.of(new BigDecimal("15.00")));
            assertThat(id.legalName()).isEqualTo(legalName());
            assertThat(id.tradeName()).isEqualTo(tradeName());
            assertThat(id.activity()).isEqualTo(activity());
        }

        @Test
        @DisplayName("withholdings may be null (field is optional)")
        void withholdings_nullable() {
            CustomerIdentification id = CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null);
            assertThat(id.withholdings()).isNull();
            assertThat(id.vatRegime()).isNull();
        }

        @Test
        @DisplayName("groupCode may be null (cliente does NOT belong to a group)")
        void groupCode_nullable() {
            CustomerIdentification id = CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null);
            assertThat(id.groupCode()).isNull();
        }

        @Test
        @DisplayName("groupCode wraps a positive value when supplied")
        void groupCode_positiveRoundTrip() {
            CustomerIdentification id = CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    GroupCode.of(12345));
            assertThat(id.groupCode()).isEqualTo(new GroupCode(12345));
        }

        @Test
        @DisplayName("IT country (previously unsupported alpha-2) is stored as a Country VO")
        void itCountry_accepted() {
            Country itCountry = Country.create("IT", "Italia");
            CustomerIdentification id = CustomerIdentification.create(
                    code(), itCountry, ResidenceType.EU,
                    VatNumber.create(new CountryCode("IT"), "IT12345678901"),
                    IdentificationType.NIF_IVA, PersonType.LEGAL,
                    VatRegime.of("R1"), null, false,
                    legalName(), tradeName(), com.digalco.erp.customer.domain.valueobjects.Activity.of(List.of("Empresa")),
                    null);
            assertThat(id.country()).isEqualTo(itCountry);
        }
    }

    // --- Inner-VO exception propagation -----------------------------------

    @Nested
    @DisplayName("inner-VO exceptions propagate through create(...)")
    class InnerVoExceptions {

        @Test
        @DisplayName("InvalidCodeException: code <= 0")
        void invalidCode_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    Code.create(0), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("InvalidNameException: blank legalName")
        void invalidLegalName_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    LegalName.create(""), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("InvalidVatNumberException: null VAT value still propagates (null-args marker)")
        void invalidVat_nullValue_propagates() {
            assertThatThrownBy(() -> VatNumber.create(countryCode(), null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("InvalidVatRegimeException: malformed vatRegime code")
        void invalidVatRegime_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, VatRegime.of("r1"), null, false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }

        @Test
        @DisplayName("InvalidWithholdingRateException: out-of-range withholding rate")
        void invalidWithholdingRate_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null,
                    WithholdingRate.of(new BigDecimal("150.00")), false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidWithholdingRateException.class);
        }

        @Test
        @DisplayName("InvalidGroupCodeException: non-positive group code")
        void invalidGroupCode_propagates() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    GroupCode.of(0)))
                    .isInstanceOf(InvalidGroupCodeException.class);
        }
    }

    // --- Null-component rejection -----------------------------------------

    @Nested
    @DisplayName("null-component rejection")
    class NullComponents {

        @Test
        @DisplayName("null code → InvalidCustomerException(code)")
        void nullCode_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    null, country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("code"));
        }

        @Test
        @DisplayName("null country → InvalidCustomerException(country)")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), null, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("country"));
        }

        @Test
        @DisplayName("null vatNumber → InvalidCustomerException(vatNumber)")
        void nullVat_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    null, IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("vatNumber"));
        }

        @Test
        @DisplayName("null legalName → InvalidCustomerException(legalName)")
        void nullLegalName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    null, tradeName(), activity(),
                    null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName → InvalidCustomerException(tradeName)")
        void nullTradeName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), country(), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), null, activity(),
                    null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerIdentification(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerIdentification accepts all-nulls verbatim — Entity → Domain bypass")
        void acceptsAllNulls() {
            CustomerIdentification id = new CustomerIdentification(
                    null, null, null, null, null, null,
                    null, null, false, null, null, null, null);
            assertThat(id.code()).isNull();
            assertThat(id.country()).isNull();
            assertThat(id.vatNumber()).isNull();
            assertThat(id.legalName()).isNull();
            assertThat(id.tradeName()).isNull();
            assertThat(id.activity()).isNull();
            assertThat(id.vatRegime()).isNull();
            assertThat(id.withholdings()).isNull();
            assertThat(id.taxInvestment()).isFalse();
            assertThat(id.groupCode()).isNull();
        }

        @Test
        @DisplayName("new CustomerIdentification preserves verbatim — no trim, no case change on Country")
        void preservesVerbatim() {
            Country es = new Country(new CountryCode("es"), null);
            CustomerIdentification id = new CustomerIdentification(
                    null, es, null, null, null, null,
                    null, null, true, null, null, null, null);
            assertThat(id.country().code().value()).isEqualTo("es");
            assertThat(id.taxInvestment()).isTrue();
        }
    }
}