package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.InvalidCodeException;
import com.digalco.erp.shared.domain.valueobjects.identity.InvalidVatNumberException;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.InvalidFinancialExpenseRateException;
import com.digalco.erp.shared.domain.valueobjects.tax.InvalidVatRegimeException;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderIdentification composite VO")
class ProviderIdentificationTest {

    // --- Builders for valid components ------------------------------------

    // The canonical provider of this file is the real Wingest provider 3366 / CHG-Meridian AG.
    private static Code code() { return Code.create(Provider3366.CODE); }

    private static Country country() {
        return Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME);
    }

    private static CountryCode countryCode() {
        return new CountryCode(Provider3366.COUNTRY_CODE);
    }

    private static VatNumber vat() {
        return VatNumber.create(countryCode(), Provider3366.VAT_NUMBER);
    }

    private static LegalName legalName() {
        return new LegalName(Provider3366.LEGAL_NAME);
    }

    private static TradeName tradeName() {
        return new TradeName(Provider3366.TRADE_NAME);
    }

    // --- Happy path --------------------------------------------------------

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) builds a record preserving every component")
        void factory_preservesEveryComponent() {
            ProviderIdentification id = ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null,
                    FinancialExpenseRate.of(BigDecimal.ZERO),
                    false,
                    legalName(), tradeName());
            assertThat(id.code()).isEqualTo(code());
            assertThat(id.country()).isEqualTo(country());
            assertThat(id.residenceType()).isEqualTo(ResidenceType.EU);
            assertThat(id.vatNumber()).isEqualTo(vat());
            assertThat(id.identificationType()).isEqualTo(IdentificationType.NIF_IVA);
            assertThat(id.personType()).isEqualTo(PersonType.LEGAL);
            assertThat(id.vatRegime())
                    .as("the real provider has no VAT regime")
                    .isNull();
            assertThat(id.financialExpenseRate()).isEqualTo(FinancialExpenseRate.of(BigDecimal.ZERO));
            assertThat(id.taxInvestment()).isFalse();
            assertThat(id.legalName()).isEqualTo(legalName());
            assertThat(id.tradeName()).isEqualTo(tradeName());
        }

        @Test
        @DisplayName("vatRegime may be null (field is optional)")
        void vatRegime_nullable() {
            ProviderIdentification id = ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName());
            assertThat(id.vatRegime()).isNull();
            assertThat(id.financialExpenseRate()).isNull();
        }

        @Test
        @DisplayName("financialExpenseRate may be null (field is optional)")
        void financialExpenseRate_nullable() {
            ProviderIdentification id = ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, VatRegime.of("R1"), null, false,
                    legalName(), tradeName());
            assertThat(id.financialExpenseRate()).isNull();
            assertThat(id.vatRegime()).isEqualTo(VatRegime.of("R1"));
        }

        @Test
        @DisplayName("taxInvestment preserves true (boolean bypasses bypass-construction rules)")
        void taxInvestment_truePreserved() {
            ProviderIdentification id = ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, true,
                    legalName(), tradeName());
            assertThat(id.taxInvestment()).isTrue();
        }

        @Test
        @DisplayName("a second country (IT) is stored as a Country VO, distinct from the canonical DE one")
        void itCountry_accepted() {
            Country itCountry = Country.create("IT", "Italia");
            ProviderIdentification id = ProviderIdentification.create(
                    code(), itCountry, ResidenceType.EU,
                    VatNumber.create(new CountryCode("IT"), "IT12345678901"),
                    IdentificationType.NIF_IVA, PersonType.LEGAL,
                    VatRegime.of("R1"), null, false,
                    legalName(), tradeName());
            assertThat(id.country()).isEqualTo(itCountry);
            assertThat(id.country()).isNotEqualTo(country());
        }
    }

    // --- Inner-VO exception propagation -----------------------------------

    @Nested
    @DisplayName("inner-VO exceptions propagate through create(...)")
    class InnerVoExceptions {

        @Test
        @DisplayName("InvalidCodeException: code <= 0")
        void invalidCode_propagates() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    Code.create(0), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("InvalidNameException: blank legalName")
        void invalidLegalName_propagates() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    LegalName.create(""), tradeName()))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("InvalidVatNumberException: null VAT value propagates")
        void invalidVat_nullValue_propagates() {
            assertThatThrownBy(() -> VatNumber.create(countryCode(), null))
                    .isInstanceOf(InvalidVatNumberException.class);
        }

        @Test
        @DisplayName("InvalidVatRegimeException: malformed vatRegime code")
        void invalidVatRegime_propagates() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), null,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, VatRegime.of("R1!"), null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }

        @Test
        @DisplayName("InvalidFinancialExpenseRateException: rate above 100")
        void invalidFinancialExpenseRate_propagates() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), null,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null,
                    FinancialExpenseRate.of(new BigDecimal("150.00")), false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidFinancialExpenseRateException.class);
        }
    }

    // --- Null-component rejection -----------------------------------------

    @Nested
    @DisplayName("null-component rejection")
    class NullComponents {

        @Test
        @DisplayName("null code → InvalidProviderException(code)")
        void nullCode_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    null, country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("code"));
        }

        @Test
        @DisplayName("null country → InvalidProviderException(country)")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), null, ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("country"));
        }

        @Test
        @DisplayName("null residenceType → InvalidProviderException(residenceType)")
        void nullResidenceType_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), null,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("residenceType"));
        }

        @Test
        @DisplayName("null vatNumber → InvalidProviderException(vatNumber)")
        void nullVat_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    null, IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("vatNumber"));
        }

        @Test
        @DisplayName("null identificationType → InvalidProviderException(identificationType)")
        void nullIdentificationType_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), null,
                    PersonType.LEGAL, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("identificationType"));
        }

        @Test
        @DisplayName("null personType → InvalidProviderException(personType)")
        void nullPersonType_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    null, null, null, false,
                    legalName(), tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("personType"));
        }

        @Test
        @DisplayName("null legalName → InvalidProviderException(legalName)")
        void nullLegalName_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    null, tradeName()))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName → InvalidProviderException(tradeName)")
        void nullTradeName_rejected() {
            assertThatThrownBy(() -> ProviderIdentification.create(
                    code(), country(), ResidenceType.EU,
                    vat(), IdentificationType.NIF_IVA,
                    PersonType.LEGAL, null, null, false,
                    legalName(), null))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new ProviderIdentification(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new ProviderIdentification accepts all-nulls verbatim — Entity → Domain bypass")
        void acceptsAllNulls() {
            ProviderIdentification id = new ProviderIdentification(
                    null, null, null, null, null, null,
                    null, null, false, null, null);
            assertThat(id.code()).isNull();
            assertThat(id.country()).isNull();
            assertThat(id.residenceType()).isNull();
            assertThat(id.vatNumber()).isNull();
            assertThat(id.identificationType()).isNull();
            assertThat(id.personType()).isNull();
            assertThat(id.vatRegime()).isNull();
            assertThat(id.financialExpenseRate()).isNull();
            assertThat(id.taxInvestment()).isFalse();
            assertThat(id.legalName()).isNull();
            assertThat(id.tradeName()).isNull();
        }

        @Test
        @DisplayName("new ProviderIdentification preserves verbatim — no trim, no case change on Country")
        void preservesVerbatim() {
            Country es = new Country(new CountryCode("es"), null);
            ProviderIdentification id = new ProviderIdentification(
                    null, es, null, null, null, null,
                    null, null, true, null, null);
            assertThat(id.country().code().value()).isEqualTo("es");
            assertThat(id.taxInvestment()).isTrue();
        }
    }
}