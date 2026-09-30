package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.exception.InvalidCodeException;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;
import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;
import com.digalco.erp.shared.domain.exception.InvalidVatRegimeException;
import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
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
 */
@DisplayName("CustomerIdentification composite VO")
class CustomerIdentificationTest {

    // --- Builders for valid components ------------------------------------

    private static Code code() { return Code.create(1); }

    private static VatNumber vat() {
        return VatNumber.create(new Country("ES"), "12345678E");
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
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, VatRegime.of("R1"),
                    WithholdingRate.of(new BigDecimal("15.00")),
                    false,
                    legalName(), tradeName(), activity());
            assertThat(id.code()).isEqualTo(code());
            assertThat(id.countryCode()).isEqualTo(new Country("ES"));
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
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity());
            assertThat(id.withholdings()).isNull();
            assertThat(id.vatRegime()).isNull();
        }

        @Test
        @DisplayName("IT country (previously unsupported alpha-2) is stored as a Country VO")
        void itCountry_accepted() {
            CustomerIdentification id = CustomerIdentification.create(
                    code(), new Country("IT"), ResidenceType.EU,
                    VatNumber.create(new Country("IT"), "IT12345678901"),
                    IdentificationType.NIF_IVA, PersonType.LEGAL,
                    VatRegime.of("R1"), null, false,
                    legalName(), tradeName(), com.digalco.erp.customer.domain.valueobjects.Activity.of(List.of("Empresa")));
            assertThat(id.countryCode()).isEqualTo(new Country("IT"));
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
                    Code.create(0), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("InvalidNameException: blank legalName")
        void invalidLegalName_propagates() {
            // Construct the inner VO via its validated factory on the fly to
            // assert propagation: LegalName.create("") throws before the
            // aggregate is reached, but the test framework still catches
            // the exception inside the lambda.
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), Country.create("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    LegalName.create(""), tradeName(), activity()))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("InvalidVatNumberException: null VAT value still propagates (null-args marker)")
        void invalidVat_nullValue_propagates() {
            // Post-ADR-006: VatNumber.create(country, value) only throws on null
            // arguments. A null VALUE still throws — this test pins that.
            assertThatThrownBy(() -> VatNumber.create(new Country("ES"), null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("InvalidVatRegimeException: malformed vatRegime code")
        void invalidVatRegime_propagates() {
            // Pass a malformed VatRegime on the fly to assert propagation:
            // VatRegime.of("r1") (lowercase) escapes from
            // CustomerIdentification.create(...) unchanged.
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, VatRegime.of("r1"), null, false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }

        @Test
        @DisplayName("InvalidWithholdingRateException: out-of-range withholding rate")
        void invalidWithholdingRate_propagates() {
            // Pass a malformed WithholdingRate on the fly to assert propagation:
            // WithholdingRate.of(new BigDecimal("150.00")) (above 100)
            // escapes from CustomerIdentification.of(...) unchanged.
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null,
                    WithholdingRate.of(new BigDecimal("150.00")), false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidWithholdingRateException.class);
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
                    null, new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("code"));
        }

        @Test
        @DisplayName("null countryCode → InvalidCustomerException(countryCode)")
        void nullCountryCode_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), null, ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("countryCode"));
        }

        @Test
        @DisplayName("null vatNumber → InvalidCustomerException(vatNumber)")
        void nullVat_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    null, IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName(), activity()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("vatNumber"));
        }

        @Test
        @DisplayName("null legalName → InvalidCustomerException(legalName)")
        void nullLegalName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    null, tradeName(), activity()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName → InvalidCustomerException(tradeName)")
        void nullTradeName_rejected() {
            assertThatThrownBy(() -> CustomerIdentification.create(
                    code(), new Country("ES"), ResidenceType.SPAIN,
                    vat(), IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL, null, null, false,
                    legalName(), null, activity()))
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
                    null, null, false, null, null, null);
            assertThat(id.code()).isNull();
            assertThat(id.countryCode()).isNull();
            assertThat(id.vatNumber()).isNull();
            assertThat(id.legalName()).isNull();
            assertThat(id.tradeName()).isNull();
            assertThat(id.activity()).isNull();
            assertThat(id.vatRegime()).isNull();
            assertThat(id.withholdings()).isNull();
            assertThat(id.taxInvestment()).isFalse();
        }

        @Test
        @DisplayName("new CustomerIdentification preserves verbatim — no trim, no case change on Country")
        void preservesVerbatim() {
            Country es = new Country("es");
            CustomerIdentification id = new CustomerIdentification(
                    null, es, null, null, null, null,
                    null, null, true, null, null, null);
            assertThat(id.countryCode().code()).isEqualTo("es");
            assertThat(id.taxInvestment()).isTrue();
        }
    }
}