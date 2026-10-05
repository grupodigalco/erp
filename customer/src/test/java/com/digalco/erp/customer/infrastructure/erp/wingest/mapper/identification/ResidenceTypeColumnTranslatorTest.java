package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ResidenceTypeColumnTranslator (apply path + read path)")
class ResidenceTypeColumnTranslatorTest {

    @Test
    @DisplayName("ResidenceType.SPAIN projects to tipivacl2 = 1")
    void residenceType_SPAIN_projects_to_tipivacl2_1() {
        assertThat(ResidenceTypeColumnTranslator.toColumn(ResidenceType.SPAIN)).isEqualTo(1);
    }

    @Test
    @DisplayName("ResidenceType.EU projects to tipivacl2 = 2")
    void residenceType_EU_projects_to_tipivacl2_2() {
        assertThat(ResidenceTypeColumnTranslator.toColumn(ResidenceType.EU)).isEqualTo(2);
    }

    @Test
    @DisplayName("ResidenceType.NON_EU projects to tipivacl2 = 3")
    void residenceType_NON_EU_projects_to_tipivacl2_3() {
        assertThat(ResidenceTypeColumnTranslator.toColumn(ResidenceType.NON_EU)).isEqualTo(3);
    }

    @Test
    @DisplayName("ResidenceType.CANARY_ISLANDS projects to tipivacl2 = 4")
    void residenceType_CANARY_ISLANDS_projects_to_tipivacl2_4() {
        assertThat(ResidenceTypeColumnTranslator.toColumn(ResidenceType.CANARY_ISLANDS)).isEqualTo(4);
    }

    @Test
    @DisplayName("ResidenceType null falls back to tipivacl2 = 1 (SPAIN default)")
    void null_residenceType_falls_back_to_tipivacl2_1() {
        assertThat(ResidenceTypeColumnTranslator.toColumn(null)).isEqualTo(1);
    }

    @Test
    @DisplayName("tipivacl2 = 1 projects to ResidenceType.SPAIN")
    void tipivacl2_1_projects_to_SPAIN() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(1)).isEqualTo(ResidenceType.SPAIN);
    }

    @Test
    @DisplayName("tipivacl2 = 2 projects to ResidenceType.EU")
    void tipivacl2_2_projects_to_EU() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(2)).isEqualTo(ResidenceType.EU);
    }

    @Test
    @DisplayName("tipivacl2 = 3 projects to ResidenceType.NON_EU")
    void tipivacl2_3_projects_to_NON_EU() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(3)).isEqualTo(ResidenceType.NON_EU);
    }

    @Test
    @DisplayName("tipivacl2 = 4 projects to ResidenceType.CANARY_ISLANDS")
    void tipivacl2_4_projects_to_CANARY_ISLANDS() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(4)).isEqualTo(ResidenceType.CANARY_ISLANDS);
    }

    @Test
    @DisplayName("tipivacl2 null falls back to ResidenceType.SPAIN (defensive default)")
    void tipivacl2_null_falls_back_to_SPAIN() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(null)).isEqualTo(ResidenceType.SPAIN);
    }

    @Test
    @DisplayName("tipivacl2 = 0 (out of range, legacy sentinel) falls back to ResidenceType.SPAIN")
    void tipivacl2_zero_falls_back_to_SPAIN() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(0)).isEqualTo(ResidenceType.SPAIN);
    }

    @Test
    @DisplayName("tipivacl2 = 5 (unknown value, beyond the enum) falls back to ResidenceType.SPAIN")
    void tipivacl2_unknown_value_falls_back_to_SPAIN() {
        assertThat(ResidenceTypeColumnTranslator.toDomain(5)).isEqualTo(ResidenceType.SPAIN);
    }
}