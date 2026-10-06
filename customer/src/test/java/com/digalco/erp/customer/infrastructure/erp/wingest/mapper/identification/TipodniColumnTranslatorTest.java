package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TipodniColumnTranslator (apply path + read path)")
class TipodniColumnTranslatorTest {

    @Nested
    @DisplayName("toColumn: IdentificationType → int (write path)")
    class ToColumn {

        @Test
        @DisplayName("IdentificationType.NIF_CIF_NIE → 0")
        void nifCifNie_projects_to_tipodni_0() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.NIF_CIF_NIE)).isEqualTo(0);
        }

        @Test
        @DisplayName("IdentificationType.NIF_IVA → 1 (DDL DEFAULT 1)")
        void nifIva_projects_to_tipodni_1() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.NIF_IVA)).isEqualTo(1);
        }

        @Test
        @DisplayName("IdentificationType.PASSPORT → 2")
        void passport_projects_to_tipodni_2() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.PASSPORT)).isEqualTo(2);
        }

        @Test
        @DisplayName("IdentificationType.OFFICIAL_DOCUMENT → 3")
        void officialDocument_projects_to_tipodni_3() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.OFFICIAL_DOCUMENT)).isEqualTo(3);
        }

        @Test
        @DisplayName("IdentificationType.RESIDENCE_CERTIFICATE → 4")
        void residenceCertificate_projects_to_tipodni_4() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.RESIDENCE_CERTIFICATE)).isEqualTo(4);
        }

        @Test
        @DisplayName("IdentificationType.OTHER_DOCUMENT → 5")
        void otherDocument_projects_to_tipodni_5() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.OTHER_DOCUMENT)).isEqualTo(5);
        }

        @Test
        @DisplayName("IdentificationType.NOT_CENSUSED → 6")
        void notCensused_projects_to_tipodni_6() {
            assertThat(TipodniColumnTranslator.toColumn(IdentificationType.NOT_CENSUSED)).isEqualTo(6);
        }

        @Test
        @DisplayName("null IdentificationType → 1 (DDL DEFAULT 1, no NPE)")
        void null_identificationType_falls_back_to_tipodni_1() {
            assertThat(TipodniColumnTranslator.toColumn(null))
                    .as("A null IdentificationType must not crash toEntity — fall back to the DDL DEFAULT (1)")
                    .isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("toDomain: int → IdentificationType (read path)")
    class ToDomain {

        @Test
        @DisplayName("tipodni = 0 → IdentificationType.NIF_CIF_NIE")
        void tipodni_0_projects_to_NIF_CIF_NIE() {
            assertThat(TipodniColumnTranslator.toDomain(0)).isEqualTo(IdentificationType.NIF_CIF_NIE);
        }

        @Test
        @DisplayName("tipodni = 1 → IdentificationType.NIF_IVA (DDL DEFAULT)")
        void tipodni_1_projects_to_NIF_IVA() {
            assertThat(TipodniColumnTranslator.toDomain(1)).isEqualTo(IdentificationType.NIF_IVA);
        }

        @Test
        @DisplayName("tipodni = 2 → IdentificationType.PASSPORT (bug-fix: read path used to ignore this)")
        void tipodni_2_projects_to_PASSPORT() {
            assertThat(TipodniColumnTranslator.toDomain(2))
                    .as("Before the refactor, IdentificationMapper.toDomain always returned NIF_CIF_NIE — PASSPORT was lost")
                    .isEqualTo(IdentificationType.PASSPORT);
        }

        @Test
        @DisplayName("tipodni = 3 → IdentificationType.OFFICIAL_DOCUMENT")
        void tipodni_3_projects_to_OFFICIAL_DOCUMENT() {
            assertThat(TipodniColumnTranslator.toDomain(3)).isEqualTo(IdentificationType.OFFICIAL_DOCUMENT);
        }

        @Test
        @DisplayName("tipodni = 4 → IdentificationType.RESIDENCE_CERTIFICATE")
        void tipodni_4_projects_to_RESIDENCE_CERTIFICATE() {
            assertThat(TipodniColumnTranslator.toDomain(4)).isEqualTo(IdentificationType.RESIDENCE_CERTIFICATE);
        }

        @Test
        @DisplayName("tipodni = 5 → IdentificationType.OTHER_DOCUMENT")
        void tipodni_5_projects_to_OTHER_DOCUMENT() {
            assertThat(TipodniColumnTranslator.toDomain(5)).isEqualTo(IdentificationType.OTHER_DOCUMENT);
        }

        @Test
        @DisplayName("tipodni = 6 → IdentificationType.NOT_CENSUSED")
        void tipodni_6_projects_to_NOT_CENSUSED() {
            assertThat(TipodniColumnTranslator.toDomain(6)).isEqualTo(IdentificationType.NOT_CENSUSED);
        }

        @ParameterizedTest(name = "tipodni = {0} (out of range, beyond the enum) → IllegalStateException")
        @ValueSource(ints = {7, 8, 9, 50, 99, 100, -1, -7})
        @DisplayName("Out-of-range tipodni values throw IllegalStateException with the offending value in the message")
        void tipodni_out_of_range_throws_IllegalStateException(int tipodni) {
            assertThatThrownBy(() -> TipodniColumnTranslator.toDomain(tipodni))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("tipodni")
                    .hasMessageContaining(String.valueOf(tipodni));
        }

        @Test
        @DisplayName("tipodni null throws IllegalStateException — DDL says NOT NULL, null is data corruption")
        void tipodni_null_throws_IllegalStateException() {
            assertThatThrownBy(() -> TipodniColumnTranslator.toDomain(null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("tipodni")
                    .hasMessageContaining("null");
        }
    }

    @Nested
    @DisplayName("Round-trip: toDomain(toColumn(t)) == t and toColumn(toDomain(n)) == n")
    class RoundTrip {

        @ParameterizedTest(name = "IdentificationType.{0} → tipodni → back to {0}")
        @CsvSource({
                "NIF_CIF_NIE",
                "NIF_IVA",
                "PASSPORT",
                "OFFICIAL_DOCUMENT",
                "RESIDENCE_CERTIFICATE",
                "OTHER_DOCUMENT",
                "NOT_CENSUSED"
        })
        @DisplayName("Every enum value survives a full toColumn + toDomain round-trip")
        void every_identificationType_round_trips_through_tipodni(String typeName) {
            IdentificationType original = IdentificationType.valueOf(typeName);

            int tipodni = TipodniColumnTranslator.toColumn(original);
            IdentificationType back = TipodniColumnTranslator.toDomain(tipodni);

            assertThat(back).isEqualTo(original);
        }

        @ParameterizedTest(name = "tipodni = {0} → IdentificationType → back to {0}")
        @CsvSource({
                "0", "1", "2", "3", "4", "5", "6"
        })
        @DisplayName("Every valid tipodni value (0..6) survives a full toDomain + toColumn round-trip")
        void every_valid_tipodni_round_trips_through_identificationType(int tipodni) {
            IdentificationType type = TipodniColumnTranslator.toDomain(tipodni);
            int back = TipodniColumnTranslator.toColumn(type);

            assertThat(back).isEqualTo(tipodni);
        }
    }
}
