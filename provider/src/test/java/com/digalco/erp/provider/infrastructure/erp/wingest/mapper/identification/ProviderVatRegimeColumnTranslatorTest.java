package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderVatRegimeColumnTranslator (apply path + read path)")
class ProviderVatRegimeColumnTranslatorTest {

    @ParameterizedTest(name = "vatRegime \"{0}\" projects to tipiva \"D\" (intracomunitario / recargo / ISP)")
    @CsvSource({
            "C6",
            "R2",
            "S6",
            "V5"
    })
    @DisplayName("Intracomunitario / recargo equivalencia / ISP codes → tipiva 'D'")
    void vatRegime_intracomunitario_codes_project_to_tipiva_D(String code) {
        assertThat(ProviderVatRegimeColumnTranslator.toColumn(VatRegime.of(code))).isEqualTo("D");
    }

    @ParameterizedTest(name = "vatRegime \"{0}\" projects to tipiva \"E\" (exento / exportación / asimilados)")
    @CsvSource({
            "R3", "R4", "R5", "R6", "R8", "R9",
            "S2", "S7", "S8", "S9",
            "SB", "SC", "SD",
            "V2"
    })
    @DisplayName("Exento / exportación / asimilados codes → tipiva 'E'")
    void vatRegime_exento_codes_project_to_tipiva_E(String code) {
        assertThat(ProviderVatRegimeColumnTranslator.toColumn(VatRegime.of(code))).isEqualTo("E");
    }

    @ParameterizedTest(name = "vatRegime \"{0}\" projects to tipiva \"M\" (unclassified default)")
    @CsvSource({
            "R1", "R7", "01", "AB"
    })
    @DisplayName("Unclassified codes → tipiva 'M' (default fallback)")
    void vatRegime_unclassified_codes_project_to_tipiva_M(String code) {
        assertThat(ProviderVatRegimeColumnTranslator.toColumn(VatRegime.of(code))).isEqualTo("M");
    }

    @Test
    @DisplayName("vatRegime null projects to tipiva 'M' (default fallback)")
    void null_vatRegime_projects_to_tipiva_M() {
        assertThat(ProviderVatRegimeColumnTranslator.toColumn(null)).isEqualTo("M");
    }

    @Test
    @DisplayName("regiva 'R1' round-trips to VatRegime with code 'R1' (typical case)")
    void regiva_R1_round_trips_to_vatRegime_R1() {
        VatRegime vatRegime = ProviderVatRegimeColumnTranslator.toDomain("R1");

        assertThat(vatRegime).isNotNull();
        assertThat(vatRegime.code()).isEqualTo("R1");
    }

    @Test
    @DisplayName("regiva 'R2' round-trips to VatRegime with code 'R2'")
    void regiva_R2_round_trips_to_vatRegime_R2() {
        VatRegime vatRegime = ProviderVatRegimeColumnTranslator.toDomain("R2");

        assertThat(vatRegime).isNotNull();
        assertThat(vatRegime.code()).isEqualTo("R2");
    }

    @Test
    @DisplayName("regiva 'AB' (alphabetic) round-trips to VatRegime with code 'AB'")
    void regiva_AB_round_trips_to_vatRegime_AB() {
        VatRegime vatRegime = ProviderVatRegimeColumnTranslator.toDomain("AB");

        assertThat(vatRegime).isNotNull();
        assertThat(vatRegime.code()).isEqualTo("AB");
    }

    @Test
    @DisplayName("regiva '01' (numeric) round-trips to VatRegime with code '01'")
    void regiva_01_round_trips_to_vatRegime_01() {
        VatRegime vatRegime = ProviderVatRegimeColumnTranslator.toDomain("01");

        assertThat(vatRegime).isNotNull();
        assertThat(vatRegime.code()).isEqualTo("01");
    }

    @Test
    @DisplayName("regiva '' (DDL default) collapses to null (no regime assigned)")
    void regiva_empty_collapses_to_null_vatRegime() {
        assertThat(ProviderVatRegimeColumnTranslator.toDomain("")).isNull();
    }

    @Test
    @DisplayName("regiva null collapses to null (defensive)")
    void regiva_null_collapses_to_null_vatRegime() {
        assertThat(ProviderVatRegimeColumnTranslator.toDomain(null)).isNull();
    }

    @ParameterizedTest(name = "regiva \"{0}\" (malformed, defensive) collapses to null")
    @ValueSource(strings = {"R", "R12", "r1", "r2", "A!"})
    @DisplayName("Malformed regiva values collapse to null — no corrupt VatRegime VO escapes the read path")
    void regiva_malformed_collapses_to_null_vatRegime(String malformed) {
        assertThat(ProviderVatRegimeColumnTranslator.toDomain(malformed)).isNull();
    }

    @Test
    @DisplayName("Mapping is asymmetric: toColumn writes the 1-char tipiva letter; toDomain reads the 2-char regiva code")
    void tipiva_and_regiva_are_asymmetric_columns() {
        // 'R1' (the VatRegime code) projects to tipiva='M' (1 char).
        // Reading tipiva='M' back through toDomain returns null — there is
        // no round-trip between tipiva (1 char) and regiva (2 chars).
        // They are distinct columns serving distinct purposes.
        String tipiva = ProviderVatRegimeColumnTranslator.toColumn(VatRegime.of("R1"));
        VatRegime fromTipiva = ProviderVatRegimeColumnTranslator.toDomain(tipiva);

        assertThat(tipiva).isEqualTo("M");
        assertThat(fromTipiva)
                .as("tipiva is a 1-char projection of the regime code; the 2-char regiva is a separate column")
                .isNull();
    }
}