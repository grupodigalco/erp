package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CifColumnTranslator (apply path + read path)")
class CifColumnTranslatorTest {

    @Test
    @DisplayName("ES vat: cif = vat verbatim, no country prefix added")
    void es_vat_preserves_cif_verbatim() {
        assertThat(CifColumnTranslator.toColumn("B12345678", CountryCode.SPAIN))
                .isEqualTo("B12345678");
    }

    @Test
    @DisplayName("PT vat: cif = 'PT' + vat (alpha-2 prefix)")
    void pt_vat_prefixes_cif_with_PT() {
        assertThat(CifColumnTranslator.toColumn("123456789", CountryCode.create("PT")))
                .isEqualTo("PT123456789");
    }

    @Test
    @DisplayName("IT vat: cif = 'IT' + vat (alpha-2 prefix)")
    void it_vat_prefixes_cif_with_IT() {
        assertThat(CifColumnTranslator.toColumn("12345678901", CountryCode.create("IT")))
                .isEqualTo("IT12345678901");
    }

    @Test
    @DisplayName("DE vat: cif = 'DE' + vat (alpha-2 prefix)")
    void de_vat_prefixes_cif_with_DE() {
        assertThat(CifColumnTranslator.toColumn("146349520", CountryCode.create("DE")))
                .isEqualTo("DE146349520");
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

    @ParameterizedTest(name = "ES vat of {0} chars projects verbatim")
    @CsvSource({
            "1",
            "10",
            "20"
    })
    @DisplayName("ES vat projects verbatim (the prefix rule does not apply to ES)")
    void es_vat_projects_verbatim(String length) {
        String vatValue = "X".repeat(Integer.parseInt(length));

        String cif = CifColumnTranslator.toColumn(vatValue, CountryCode.SPAIN);

        assertThat(cif).hasSize(Integer.parseInt(length)).isEqualTo(vatValue);
    }

    @Test
    @DisplayName("PT vat of 18 chars + 'PT' prefix = cif of 20 chars (exact varchar(20) boundary)")
    void pt_vat_18_chars_composes_to_cif_20() {
        String vatValue = "Y".repeat(18);

        String cif = CifColumnTranslator.toColumn(vatValue, CountryCode.create("PT"));

        assertThat(cif)
                .hasSize(20)
                .isEqualTo("PT" + vatValue);
    }

    @Test
    @DisplayName("PT vat round-trips: toColumn (apply) + toDomain (read) reconstructs the original vat value")
    void pt_vat_round_trips_through_cif() {
        String originalVat = "123456789";

        String cif = CifColumnTranslator.toColumn(originalVat, CountryCode.create("PT"));
        VatNumber back = CifColumnTranslator.toDomain(cif, Country.create("PT", "Portugal"));

        assertThat(cif).isEqualTo("PT123456789");
        assertThat(back.value()).isEqualTo(originalVat);
    }

    @Test
    @DisplayName("DE vat round-trips: toColumn (apply) + toDomain (read) reconstructs the original vat value")
    void de_vat_round_trips_through_cif() {
        String originalVat = "146349520";

        String cif = CifColumnTranslator.toColumn(originalVat, CountryCode.create("DE"));
        VatNumber back = CifColumnTranslator.toDomain(cif, Country.create("DE", "Deutschland"));

        assertThat(cif).isEqualTo("DE146349520");
        assertThat(back.value()).isEqualTo(originalVat);
    }
}
