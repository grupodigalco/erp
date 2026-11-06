package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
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

    private static ProviderIdentificationDto baseDto(String legalName, String tradeName,
                                                     BigDecimal financialExpenseRate) {
        return new ProviderIdentificationDto(
                1, new CountryDto("es", "España"), ResidenceType.SPAIN,
                "12345678E", IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                "R1", financialExpenseRate, false,
                legalName, tradeName);
    }

    private static ProviderIdentification domainInstance() {
        return ProviderIdentification.create(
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
            assertThat(rebuilt.code().value()).isEqualTo(1);
            assertThat(rebuilt.country().code().value()).isEqualTo("ES");
            assertThat(rebuilt.residenceType()).isEqualTo(ResidenceType.SPAIN);
            assertThat(rebuilt.vatNumber().value()).isEqualTo("12345678E");
            assertThat(rebuilt.identificationType()).isEqualTo(IdentificationType.NIF_CIF_NIE);
            assertThat(rebuilt.personType()).isEqualTo(PersonType.LEGAL);
            assertThat(rebuilt.vatRegime()).isEqualTo(VatRegime.of("R1"));
            assertThat(rebuilt.financialExpenseRate())
                    .isEqualTo(FinancialExpenseRate.of(new BigDecimal("15.00")));
            assertThat(rebuilt.taxInvestment()).isFalse();
            assertThat(rebuilt.legalName()).isEqualTo(LegalName.create("Acme S.L."));
            assertThat(rebuilt.tradeName()).isEqualTo(TradeName.create("Acme"));
        }
    }

    @Nested
    @DisplayName("toDomain() validation propagation")
    class ValidationPropagation {

        @Test
        @DisplayName("blank legalName in DTO raises InvalidNameException (legalName invariant)")
        void blankLegalNameRejected() {
            assertThatThrownBy(() -> baseDto("", "Acme", new BigDecimal("15.00")).toDomain())
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName in DTO is replicated from legalName (Datom convention)")
        void nullTradeName_replicatedFromLegalName() {
            ProviderIdentification id = baseDto("Acme S.L.", null, new BigDecimal("15.00")).toDomain();
            assertThat(id.tradeName().value()).isEqualTo("Acme S.L.");
        }
    }

    @Nested
    @DisplayName("vatRegime case normalisation")
    class VatRegimeCaseNormalisation {

        @Test
        @DisplayName("a lowercase vatRegime 'r1' is normalised to the canonical code 'R1'")
        void lowercaseVatRegime_normalisedToUppercase() {
            ProviderIdentificationDto dto = new ProviderIdentificationDto(
                    1, new CountryDto("es", "España"), ResidenceType.SPAIN,
                    "12345678E", IdentificationType.NIF_CIF_NIE, PersonType.LEGAL,
                    "r1", new BigDecimal("15.00"), false,
                    "Acme S.L.", "Acme");

            assertThat(dto.toDomain().vatRegime().code()).isEqualTo("R1");
        }
    }

    @Nested
    @DisplayName("from(domain) null-safe projection")
    class FromDomainNullSafe {

        @Test
        @DisplayName("Absent legalName projects to a null field instead of throwing")
        void absentLegalName_projects_to_null() {
            Country country = Country.create("ES", "España");
            ProviderIdentification original = new ProviderIdentification(
                    Code.create(1),
                    country,
                    ResidenceType.SPAIN,
                    VatNumber.create(country.code(), "12345678E"),
                    IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL,
                    VatRegime.of("R1"),
                    FinancialExpenseRate.of(new BigDecimal("15.00")),
                    false,
                    null,
                    TradeName.create("Acme"));

            ProviderIdentificationDto dto = ProviderIdentificationDto.from(original);

            assertThat(dto.legalName()).isNull();
            assertThat(dto.tradeName()).isEqualTo("Acme");
        }
    }
}