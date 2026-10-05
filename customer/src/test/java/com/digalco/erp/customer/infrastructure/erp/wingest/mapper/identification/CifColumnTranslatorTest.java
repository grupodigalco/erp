package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CifColumnTranslator (apply path + read path)")
class CifColumnTranslatorTest {

    @Test
    @DisplayName("CIF_MAX constant pins the DDL varchar(20) cap")
    void cifMax_constant_is_20() {
        assertThat(CifColumnTranslator.CIF_MAX).isEqualTo(20);
    }

    @Test
    @DisplayName("ES customer: cif = vat verbatim, no country prefix added")
    void es_vat_preserves_cif_verbatim() {
        CustomerIdentification id = identificationWithCountry(
                Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678");

        assertThat(CifColumnTranslator.toColumn(id)).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("PT customer: cif = 'PT' + vat (alpha-2 prefix)")
    void pt_vat_prefixes_cif_with_PT() {
        CustomerIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, "123456789");

        assertThat(CifColumnTranslator.toColumn(id)).isEqualTo("PT123456789");
    }

    @Test
    @DisplayName("IT customer: cif = 'IT' + vat (alpha-2 prefix)")
    void it_vat_prefixes_cif_with_IT() {
        CustomerIdentification id = identificationWithCountry(
                Country.create("IT", "Italia"), ResidenceType.EU, "12345678901");

        assertThat(CifColumnTranslator.toColumn(id)).isEqualTo("IT12345678901");
    }

    @Test
    @DisplayName("ES cif 'B12345678' round-trips to VatNumber with value 'B12345678' (no prefix)")
    void es_cif_round_trips_to_vat_verbatim() {
        VatNumber vat = CifColumnTranslator.toDomain(
                "B12345678", Country.create("ES", "España"));

        assertThat(vat.value()).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("PT cif 'PT123456789' round-trips to VatNumber with value '123456789' (prefix stripped)")
    void pt_cif_with_prefix_strips_to_vat() {
        VatNumber vat = CifColumnTranslator.toDomain(
                "PT123456789", Country.create("PT", "Portugal"));

        assertThat(vat.value()).isEqualTo("123456789");
    }

    @Test
    @DisplayName("PT cif without prefix (legacy data) keeps vat verbatim — defensive read path")
    void pt_cif_without_prefix_preserves_vat_verbatim() {
        VatNumber vat = CifColumnTranslator.toDomain(
                "123456789", Country.create("PT", "Portugal"));

        assertThat(vat.value())
                .as("Legacy rows without the alpha-2 prefix must NOT crash — keep the vat verbatim")
                .isEqualTo("123456789");
    }

    @Test
    @DisplayName("null cif collapses to VatNumber with empty value (legacy tolerance)")
    void null_cif_collapses_to_empty_vat() {
        VatNumber vat = CifColumnTranslator.toDomain(
                null, Country.create("ES", "España"));

        assertThat(vat.value()).isEqualTo("");
    }

    @ParameterizedTest(name = "ES vat of {0} chars fits cif of {0} chars (≤ CIF_MAX)")
    @CsvSource({
            "1",
            "10",
            "20"
    })
    @DisplayName("ES vat within CIF_MAX projects verbatim (no overflow at the boundary)")
    void es_vat_within_cifMax_fits_verbatim(String length) {
        String vatValue = "X".repeat(Integer.parseInt(length));
        CustomerIdentification id = identificationWithCountry(
                Country.create("ES", "España"), ResidenceType.SPAIN, vatValue);

        String cif = CifColumnTranslator.toColumn(id);

        assertThat(cif).hasSize(Integer.parseInt(length)).isEqualTo(vatValue);
        assertThat(cif.length()).isLessThanOrEqualTo(CifColumnTranslator.CIF_MAX);
    }

    @Test
    @DisplayName("PT vat of 18 chars + 'PT' prefix = cif of 20 chars (exact CIF_MAX boundary)")
    void pt_vat_18_chars_composes_to_cifMax_20() {
        String vatValue = "Y".repeat(18);
        CustomerIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, vatValue);

        String cif = CifColumnTranslator.toColumn(id);

        assertThat(cif)
                .hasSize(CifColumnTranslator.CIF_MAX)
                .isEqualTo("PT" + vatValue);
    }

    @Test
    @DisplayName("PT vat round-trips: toColumn (apply) + toDomain (read) reconstructs the original vat value")
    void pt_vat_round_trips_through_cif() {
        String originalVat = "123456789";
        CustomerIdentification id = identificationWithCountry(
                Country.create("PT", "Portugal"), ResidenceType.EU, originalVat);

        String cif = CifColumnTranslator.toColumn(id);
        VatNumber back = CifColumnTranslator.toDomain(cif, Country.create("PT", "Portugal"));

        assertThat(cif).isEqualTo("PT123456789");
        assertThat(back.value()).isEqualTo(originalVat);
    }

    // --------------------------------------------------------------------
    // Builder for CustomerIdentification with a custom country + vat.
    // Mirrors the shape of the helper used in CustomerEntityMapperTest
    // but lives here so each translator test stays self-contained.
    // --------------------------------------------------------------------

    private static CustomerIdentification identificationWithCountry(
            Country country, ResidenceType residenceType, String vatValue) {
        return CustomerIdentification.create(
                Code.create(1001),
                country,
                residenceType,
                VatNumber.create(country.code(), vatValue),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(List.of("EMPP")),
                null);
    }
}