package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderCifColumnTranslator (apply path + read path)")
class ProviderCifColumnTranslatorTest {

    @Test
    @DisplayName("CIF_MAX constant pins the DDL varchar(20) cap")
    void cifMax_constant_is_20() {
        assertThat(ProviderCifColumnTranslator.CIF_MAX).isEqualTo(20);
    }

    @Test
    @DisplayName("ES provider: cif = vat verbatim, no country prefix added")
    void es_vat_preserves_cif_verbatim() {
        ProviderIdentification id = identificationWithCountry(
                Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678");

        assertThat(ProviderCifColumnTranslator.toColumn(id)).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("PT provider: cif = 'PT' + vat (alpha-2 prefix)")
    void pt_vat_prefixes_cif_with_PT() {
        ProviderIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, "123456789");

        assertThat(ProviderCifColumnTranslator.toColumn(id)).isEqualTo("PT123456789");
    }

    @Test
    @DisplayName("IT provider: cif = 'IT' + vat (alpha-2 prefix)")
    void it_vat_prefixes_cif_with_IT() {
        ProviderIdentification id = identificationWithCountry(
                Country.create("IT", "Italia"), ResidenceType.EU, "12345678901");

        assertThat(ProviderCifColumnTranslator.toColumn(id)).isEqualTo("IT12345678901");
    }

    @Test
    @DisplayName("ES cif 'B12345678' round-trips to VatNumber with value 'B12345678' (no prefix)")
    void es_cif_round_trips_to_vat_verbatim() {
        VatNumber vat = ProviderCifColumnTranslator.toDomain(
                "B12345678", Country.create("ES", "España"));

        assertThat(vat.value()).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("PT cif 'PT123456789' round-trips to VatNumber with value '123456789' (prefix stripped)")
    void pt_cif_with_prefix_strips_to_vat() {
        VatNumber vat = ProviderCifColumnTranslator.toDomain(
                "PT123456789", Country.create("PT", "Portugal"));

        assertThat(vat.value()).isEqualTo("123456789");
    }

    @Test
    @DisplayName("PT cif without prefix (legacy data) keeps vat verbatim — defensive read path")
    void pt_cif_without_prefix_preserves_vat_verbatim() {
        VatNumber vat = ProviderCifColumnTranslator.toDomain(
                "123456789", Country.create("PT", "Portugal"));

        assertThat(vat.value())
                .as("Legacy rows without the alpha-2 prefix must NOT crash — keep the vat verbatim")
                .isEqualTo("123456789");
    }

    @Test
    @DisplayName("null cif collapses to VatNumber with empty value (legacy tolerance)")
    void null_cif_collapses_to_empty_vat() {
        VatNumber vat = ProviderCifColumnTranslator.toDomain(
                null, Country.create("ES", "España"));

        assertThat(vat.value()).isEqualTo("");
    }

    @Test
    @DisplayName("PT vat of 18 chars + 'PT' prefix = cif of 20 chars (exact CIF_MAX boundary)")
    void pt_vat_18_chars_composes_to_cifMax_20() {
        String vatValue = "Y".repeat(18);
        ProviderIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, vatValue);

        String cif = ProviderCifColumnTranslator.toColumn(id);

        assertThat(cif)
                .hasSize(ProviderCifColumnTranslator.CIF_MAX)
                .isEqualTo("PT" + vatValue);
    }

    @Test
    @DisplayName("PT vat round-trips: toColumn (apply) + toDomain (read) reconstructs the original vat value")
    void pt_vat_round_trips_through_cif() {
        String originalVat = "123456789";
        ProviderIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, originalVat);

        String cif = ProviderCifColumnTranslator.toColumn(id);
        VatNumber back = ProviderCifColumnTranslator.toDomain(cif, Country.create("PT", "Portugal"));

        assertThat(cif).isEqualTo("PT123456789");
        assertThat(back.value()).isEqualTo(originalVat);
    }

    @Test
    @DisplayName("DE provider: cif = 'DE' + vat (alpha-2 prefix)")
    void de_vat_prefixes_cif_with_DE() {
        ProviderIdentification id = canonicalIdentification();

        assertThat(ProviderCifColumnTranslator.toColumn(id)).isEqualTo(Provider3366.CIF_COLUMN);
    }

    @Test
    @DisplayName("DE cif 'DE146349520' round-trips to VatNumber with value '146349520' (prefix stripped)")
    void de_cif_with_prefix_strips_to_vat() {
        VatNumber vat = ProviderCifColumnTranslator.toDomain(
                Provider3366.CIF_COLUMN, Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));

        assertThat(vat.value()).isEqualTo(Provider3366.VAT_NUMBER);
    }

    @Test
    @DisplayName("DE vat round-trips: toColumn (apply) + toDomain (read) reconstructs the original vat value")
    void de_vat_round_trips_through_cif() {
        ProviderIdentification id = canonicalIdentification();

        String cif = ProviderCifColumnTranslator.toColumn(id);
        VatNumber back = ProviderCifColumnTranslator.toDomain(
                cif, Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));

        assertThat(cif).isEqualTo(Provider3366.CIF_COLUMN);
        assertThat(back.value()).isEqualTo(Provider3366.VAT_NUMBER);
    }

    // --------------------------------------------------------------------
    // Builder for ProviderIdentification with a custom country + vat.
    // Mirrors the shape used in the customer test files so each translator
    // test stays self-contained.
    // --------------------------------------------------------------------

    private static ProviderIdentification identificationWithCountry(
            Country country, ResidenceType residenceType, String vatValue) {
        return ProviderIdentification.create(
                Code.create(1001),
                country,
                residenceType,
                VatNumber.create(country.code(), vatValue),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                FinancialExpenseRate.of(new BigDecimal("3.50")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"));
    }

    private static ProviderIdentification canonicalIdentification() {
        return ProviderIdentification.create(
                Code.create(Provider3366.CODE),
                Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME),
                ResidenceType.EU,
                VatNumber.create(Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME).code(),
                        Provider3366.VAT_NUMBER),
                IdentificationType.NIF_IVA,
                PersonType.LEGAL,
                null,
                FinancialExpenseRate.of(BigDecimal.ZERO),
                false,
                LegalName.create(Provider3366.LEGAL_NAME),
                TradeName.create(Provider3366.TRADE_NAME));
    }
}
