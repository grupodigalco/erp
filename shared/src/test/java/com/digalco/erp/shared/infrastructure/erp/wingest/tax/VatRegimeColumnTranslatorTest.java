package com.digalco.erp.shared.infrastructure.erp.wingest.tax;

import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("VatRegimeColumnTranslator (canonical Wingest representation of a VAT regime)")
class VatRegimeColumnTranslatorTest {

    @Nested
    @DisplayName("VAT type column (TIPIVACLI / TIPIVA)")
    class VatTypeColumn {

        @ParameterizedTest(name = "vatRegime \"{0}\" projects to the VAT type column \"D\" (intra-community / surcharge / ISP)")
        @CsvSource({
                "C6",
                "R2",
                "S6",
                "V5"
        })
        @DisplayName("Intra-community / equivalent-surcharge / ISP codes → 'D'")
        void intraCommunityCodes_projectToD(String code) {
            assertThat(VatRegimeColumnTranslator.toVatTypeColumn(VatRegime.of(code))).isEqualTo("D");
        }

        @ParameterizedTest(name = "vatRegime \"{0}\" projects to the VAT type column \"E\" (exempt / export / assimilated)")
        @CsvSource({
                "R3", "R4", "R5", "R6", "R8", "R9",
                "S2", "S7", "S8", "S9",
                "SB", "SC", "SD",
                "V2"
        })
        @DisplayName("Exempt / export / assimilated codes → 'E'")
        void exemptCodes_projectToE(String code) {
            assertThat(VatRegimeColumnTranslator.toVatTypeColumn(VatRegime.of(code))).isEqualTo("E");
        }

        @ParameterizedTest(name = "vatRegime \"{0}\" projects to the VAT type column \"M\" (unclassified default)")
        @CsvSource({
                "R1", "R7", "01", "AB"
        })
        @DisplayName("Unclassified codes → 'M' (default fallback)")
        void unclassifiedCodes_projectToM(String code) {
            assertThat(VatRegimeColumnTranslator.toVatTypeColumn(VatRegime.of(code))).isEqualTo("M");
        }

        @Test
        @DisplayName("a null vatRegime projects to the VAT type column 'M' (default fallback)")
        void nullVatRegime_projectsToM() {
            assertThat(VatRegimeColumnTranslator.toVatTypeColumn(null)).isEqualTo("M");
        }
    }

    @Nested
    @DisplayName("REGIVA column")
    class RegivaColumn {

        @Test
        @DisplayName("the regime code is written verbatim in REGIVA")
        void regimeCode_writtenVerbatim() {
            assertThat(VatRegimeColumnTranslator.toRegivaColumn(VatRegime.of("R1"))).isEqualTo("R1");
        }

        @Test
        @DisplayName("a lowercase regime is already canonical, so REGIVA carries 'R1'")
        void lowercaseRegime_writtenCanonically() {
            assertThat(VatRegimeColumnTranslator.toRegivaColumn(VatRegime.of("r1"))).isEqualTo("R1");
        }

        @Test
        @DisplayName("a null regime writes the empty sentinel in REGIVA (the column is NOT NULL)")
        void nullRegime_writesTheEmptySentinel() {
            assertThat(VatRegimeColumnTranslator.toRegivaColumn(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("read path")
    class ReadPath {

        @Test
        @DisplayName("REGIVA 'R1' round-trips to the VatRegime with code 'R1'")
        void regiva_R1_roundTrips() {
            VatRegime vatRegime = VatRegimeColumnTranslator.toDomain("R1");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("REGIVA 'AB' (alphabetic) round-trips to the VatRegime with code 'AB'")
        void regiva_AB_roundTrips() {
            VatRegime vatRegime = VatRegimeColumnTranslator.toDomain("AB");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("AB");
        }

        @Test
        @DisplayName("REGIVA '01' (numeric) round-trips to the VatRegime with code '01'")
        void regiva_01_roundTrips() {
            VatRegime vatRegime = VatRegimeColumnTranslator.toDomain("01");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("01");
        }

        @Test
        @DisplayName("a lowercase REGIVA is normalised to its canonical uppercase code")
        void regiva_lowercase_normalised() {
            VatRegime vatRegime = VatRegimeColumnTranslator.toDomain("r1");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("REGIVA '' (DDL default) collapses to null (no regime assigned)")
        void regiva_empty_collapsesToNull() {
            assertThat(VatRegimeColumnTranslator.toDomain("")).isNull();
        }

        @Test
        @DisplayName("REGIVA null collapses to null (defensive)")
        void regiva_null_collapsesToNull() {
            assertThat(VatRegimeColumnTranslator.toDomain(null)).isNull();
        }

        @ParameterizedTest(name = "REGIVA \"{0}\" (malformed, defensive) collapses to null")
        @ValueSource(strings = {"R", "R12", "A!"})
        @DisplayName("Malformed REGIVA values collapse to null — no corrupt VatRegime VO escapes the read path")
        void regiva_malformed_collapsesToNull(String malformed) {
            assertThat(VatRegimeColumnTranslator.toDomain(malformed)).isNull();
        }
    }

    @Nested
    @DisplayName("column asymmetry")
    class ColumnAsymmetry {

        @Test
        @DisplayName("the VAT type column (1 char) and REGIVA (2 chars) are distinct columns")
        void vatTypeColumnAndRegiva_areDistinctColumns() {
            // The VAT type column carries the 1-char projection of the regime code
            // ('R1' → 'M'); REGIVA carries the 2-char code verbatim. Reading the
            // 1-char value back through toDomain yields null — there is no
            // round-trip between the two columns.
            String vatType = VatRegimeColumnTranslator.toVatTypeColumn(VatRegime.of("R1"));
            VatRegime fromVatType = VatRegimeColumnTranslator.toDomain(vatType);

            assertThat(vatType).isEqualTo("M");
            assertThat(fromVatType)
                    .as("the VAT type column is a 1-char projection; REGIVA is a separate column")
                    .isNull();
        }
    }
}
