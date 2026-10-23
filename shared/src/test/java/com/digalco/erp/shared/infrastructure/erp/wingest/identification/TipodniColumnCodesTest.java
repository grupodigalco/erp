package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TipodniColumnCodes (Wingest TIPODNI ↔ IdentificationType)")
class TipodniColumnCodesTest {

    @ParameterizedTest(name = "IdentificationType.{0} → tipodni {1}")
    @CsvSource({
            "NIF_CIF_NIE, 0",
            "NIF_IVA, 1",
            "PASSPORT, 2",
            "OFFICIAL_DOCUMENT, 3",
            "RESIDENCE_CERTIFICATE, 4",
            "OTHER_DOCUMENT, 5",
            "NOT_CENSUSED, 6"
    })
    @DisplayName("Every IdentificationType maps to its fixed Wingest tipodni code")
    void every_identificationType_maps_to_its_code(String typeName, int expected) {
        assertThat(TipodniColumnCodes.codeOf(IdentificationType.valueOf(typeName))).isEqualTo(expected);
    }

    @Test
    @DisplayName("null IdentificationType → 1 (DDL DEFAULT 1, no NPE)")
    void null_identificationType_falls_back_to_code_1() {
        assertThat(TipodniColumnCodes.codeOf(null)).isEqualTo(1);
    }

    @ParameterizedTest(name = "tipodni {0} → IdentificationType.{1}")
    @CsvSource({
            "0, NIF_CIF_NIE",
            "1, NIF_IVA",
            "2, PASSPORT",
            "3, OFFICIAL_DOCUMENT",
            "4, RESIDENCE_CERTIFICATE",
            "5, OTHER_DOCUMENT",
            "6, NOT_CENSUSED"
    })
    @DisplayName("Every valid tipodni code maps back to its IdentificationType")
    void every_code_maps_back_to_its_identificationType(int tipodni, String typeName) {
        assertThat(TipodniColumnCodes.typeOf(tipodni)).isEqualTo(IdentificationType.valueOf(typeName));
    }

    @ParameterizedTest(name = "tipodni {0} (out of range) → IllegalStateException")
    @ValueSource(ints = {7, 8, 50, -1})
    @DisplayName("Out-of-range tipodni codes throw IllegalStateException with the offending value")
    void out_of_range_code_throws_IllegalStateException(int tipodni) {
        assertThatThrownBy(() -> TipodniColumnCodes.typeOf(tipodni))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("tipodni")
                .hasMessageContaining(String.valueOf(tipodni));
    }

    @Test
    @DisplayName("null tipodni throws IllegalStateException — DDL says NOT NULL, null is data corruption")
    void null_tipodni_throws_IllegalStateException() {
        assertThatThrownBy(() -> TipodniColumnCodes.typeOf(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("tipodni")
                .hasMessageContaining("null");
    }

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
    @DisplayName("Every IdentificationType survives a full codeOf + typeOf round-trip")
    void every_identificationType_round_trips(String typeName) {
        IdentificationType original = IdentificationType.valueOf(typeName);

        assertThat(TipodniColumnCodes.typeOf(TipodniColumnCodes.codeOf(original))).isEqualTo(original);
    }
}
