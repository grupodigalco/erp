package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderIdentificationDto.toDomain()")
class ProviderIdentificationDtoTest {

    // The canonical provider of this file is the real Wingest provider 3366 / CHG-Meridian AG:
    // a German provider with no VAT regime and no financial expense rate.
    private static ProviderIdentificationDto baseDto(String legalName, String tradeName,
                                                     BigDecimal financialExpenseRate) {
        return new ProviderIdentificationDto(
                Provider3366.CODE,
                new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                ResidenceType.EU,
                Provider3366.VAT_NUMBER, IdentificationType.NIF_IVA, PersonType.LEGAL,
                null, financialExpenseRate, false,
                legalName, tradeName);
    }

    private static ProviderIdentification domainInstance() {
        return ProviderIdentification.create(
                Code.create(Provider3366.CODE),
                Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                ResidenceType.EU,
                VatNumber.create(new CountryCode(Provider3366.COUNTRY_CODE), Provider3366.VAT_NUMBER),
                IdentificationType.NIF_IVA,
                PersonType.LEGAL,
                null,
                FinancialExpenseRate.of(BigDecimal.ZERO),
                false,
                LegalName.create(Provider3366.LEGAL_NAME),
                TradeName.create(Provider3366.TRADE_NAME));
    }

    @Nested
    @DisplayName("from(domain) round-trip")
    class FromDomainRoundTrip {

        @Test
        @DisplayName("from(domain) followed by toDomain() returns an equivalent ProviderIdentification")
        void from_domain_thenToDomain_returnsEquivalent() {
            ProviderIdentification original = domainInstance();
            ProviderIdentificationDto dto = ProviderIdentificationDto.from(original);
            ProviderIdentification rebuilt = dto.toDomain();
            assertThat(rebuilt).isEqualTo(original);
            assertThat(rebuilt.code().value()).isEqualTo(Provider3366.CODE);
            assertThat(rebuilt.country().code().value()).isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(rebuilt.country().name()).isEqualTo(Provider3366.COUNTRY_NAME);
            assertThat(rebuilt.residenceType()).isEqualTo(ResidenceType.EU);
            assertThat(rebuilt.vatNumber().value()).isEqualTo(Provider3366.VAT_NUMBER);
            assertThat(rebuilt.identificationType()).isEqualTo(IdentificationType.NIF_IVA);
            assertThat(rebuilt.personType()).isEqualTo(PersonType.LEGAL);
            assertThat(rebuilt.vatRegime())
                    .as("the real provider has no VAT regime — its absence is preserved")
                    .isNull();
            assertThat(rebuilt.financialExpenseRate())
                    .isEqualTo(FinancialExpenseRate.of(BigDecimal.ZERO));
            assertThat(rebuilt.taxInvestment()).isFalse();
            assertThat(rebuilt.legalName()).isEqualTo(LegalName.create(Provider3366.LEGAL_NAME));
            assertThat(rebuilt.tradeName()).isEqualTo(TradeName.create(Provider3366.TRADE_NAME));
        }

        @Test
        @DisplayName("from(domain) carries a VAT regime verbatim (the DTO contract is generic)")
        void from_domain_carries_a_vat_regime_verbatim() {
            ProviderIdentification original = ProviderIdentification.create(
                    Code.create(1),
                    Country.create("ES", "España"),
                    ResidenceType.SPAIN,
                    VatNumber.create(new CountryCode("ES"), "12345678E"),
                    IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL,
                    VatRegime.of("R1"),
                    FinancialExpenseRate.of(new BigDecimal("15.00")),
                    false,
                    LegalName.create("Acme S.L."),
                    TradeName.create("Acme"));

            ProviderIdentification rebuilt = ProviderIdentificationDto.from(original).toDomain();

            assertThat(rebuilt.vatRegime()).isEqualTo(VatRegime.of("R1"));
        }
    }

    @Nested
    @DisplayName("toDomain() validation propagation")
    class ValidationPropagation {

        @Test
        @DisplayName("blank legalName in DTO raises InvalidNameException (legalName invariant)")
        void blankLegalNameRejected() {
            assertThatThrownBy(() -> baseDto("", Provider3366.TRADE_NAME, BigDecimal.ZERO).toDomain())
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName in DTO is replicated from legalName (Datom convention)")
        void nullTradeName_replicatedFromLegalName() {
            ProviderIdentification id = baseDto(Provider3366.LEGAL_NAME, null, BigDecimal.ZERO).toDomain();
            assertThat(id.tradeName().value()).isEqualTo(Provider3366.LEGAL_NAME);
        }
    }

    @Nested
    @DisplayName("vatRegime case normalisation")
    class VatRegimeCaseNormalisation {

        @Test
        @DisplayName("a lowercase vatRegime 'r1' is normalised to the canonical code 'R1'")
        void lowercaseVatRegime_normalisedToUppercase() {
            ProviderIdentificationDto dto = new ProviderIdentificationDto(
                    Provider3366.CODE,
                    new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                    ResidenceType.EU,
                    Provider3366.VAT_NUMBER, IdentificationType.NIF_IVA, PersonType.LEGAL,
                    "r1", BigDecimal.ZERO, false,
                    Provider3366.LEGAL_NAME, Provider3366.TRADE_NAME);

            assertThat(dto.toDomain().vatRegime().code()).isEqualTo("R1");
        }
    }

    @Nested
    @DisplayName("from(domain) null-safe projection")
    class FromDomainNullSafe {

        @Test
        @DisplayName("Absent legalName projects to a null field instead of throwing")
        void absentLegalName_projects_to_null() {
            Country country = Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME);
            ProviderIdentification original = new ProviderIdentification(
                    Code.create(Provider3366.CODE),
                    country,
                    ResidenceType.EU,
                    VatNumber.create(country.code(), Provider3366.VAT_NUMBER),
                    IdentificationType.NIF_IVA,
                    PersonType.LEGAL,
                    null,
                    FinancialExpenseRate.of(BigDecimal.ZERO),
                    false,
                    null,
                    TradeName.create(Provider3366.TRADE_NAME));

            ProviderIdentificationDto dto = ProviderIdentificationDto.from(original);

            assertThat(dto.legalName()).isNull();
            assertThat(dto.tradeName()).isEqualTo(Provider3366.TRADE_NAME);
        }
    }
}
