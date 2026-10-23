package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ResidenceTypeColumnCodes (Wingest TIPIVACL2 ↔ ResidenceType)")
class ResidenceTypeColumnCodesTest {

    @ParameterizedTest(name = "ResidenceType.{0} → tipivacl2 {1}")
    @CsvSource({
            "SPAIN, 1",
            "EU, 2",
            "NON_EU, 3",
            "CANARY_ISLANDS, 4"
    })
    @DisplayName("Every ResidenceType maps to its fixed Wingest tipivacl2 code")
    void every_residenceType_maps_to_its_code(String typeName, int expected) {
        assertThat(ResidenceTypeColumnCodes.codeOf(ResidenceType.valueOf(typeName))).isEqualTo(expected);
    }

    @Test
    @DisplayName("null ResidenceType → 1 (SPAIN default)")
    void null_residenceType_falls_back_to_code_1() {
        assertThat(ResidenceTypeColumnCodes.codeOf(null)).isEqualTo(ResidenceTypeColumnCodes.SPAIN_CODE);
    }

    @ParameterizedTest(name = "tipivacl2 {0} → ResidenceType.{1}")
    @CsvSource({
            "1, SPAIN",
            "2, EU",
            "3, NON_EU",
            "4, CANARY_ISLANDS"
    })
    @DisplayName("Every valid tipivacl2 code maps back to its ResidenceType")
    void every_code_maps_back_to_its_residenceType(int tipivacl2, String typeName) {
        assertThat(ResidenceTypeColumnCodes.typeOf(tipivacl2)).isEqualTo(ResidenceType.valueOf(typeName));
    }

    @ParameterizedTest(name = "tipivacl2 {0} (null or out of range) → ResidenceType.SPAIN")
    @ValueSource(ints = {0, 5, 99})
    @DisplayName("Unknown tipivacl2 codes fall back to ResidenceType.SPAIN")
    void unknown_code_falls_back_to_SPAIN(int tipivacl2) {
        assertThat(ResidenceTypeColumnCodes.typeOf(tipivacl2)).isEqualTo(ResidenceType.SPAIN);
    }

    @Test
    @DisplayName("null tipivacl2 falls back to ResidenceType.SPAIN")
    void null_code_falls_back_to_SPAIN() {
        assertThat(ResidenceTypeColumnCodes.typeOf(null)).isEqualTo(ResidenceType.SPAIN);
    }

    @ParameterizedTest(name = "tipivacl2 {0} → Spanish fiscal territory")
    @ValueSource(ints = {1, 4})
    @DisplayName("Spain and Canary Islands are recognised as Spanish residence")
    void spanish_codes_are_recognised(int tipivacl2) {
        assertThat(ResidenceTypeColumnCodes.isSpanishResidence(tipivacl2)).isTrue();
    }

    @ParameterizedTest(name = "tipivacl2 {0} → not a Spanish fiscal territory")
    @ValueSource(ints = {2, 3, 0, 5})
    @DisplayName("EU, NON_EU and unknown codes are not Spanish residence")
    void non_spanish_codes_are_rejected(int tipivacl2) {
        assertThat(ResidenceTypeColumnCodes.isSpanishResidence(tipivacl2)).isFalse();
    }

    @Test
    @DisplayName("null tipivacl2 is not a Spanish residence (null is handled by the caller)")
    void null_code_is_not_spanish() {
        assertThat(ResidenceTypeColumnCodes.isSpanishResidence(null)).isFalse();
    }
}
