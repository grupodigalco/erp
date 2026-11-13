package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GroupCodeColumnTranslator (apply path + read path)")
class GroupCodeColumnTranslatorTest {

    @Test
    @DisplayName("GroupCode(1) projects to codter = '1'")
    void groupCode_value_1_projects_to_codter_1() {
        assertThat(GroupCodeColumnTranslator.toColumn(GroupCode.create(1))).isEqualTo("1");
    }

    @Test
    @DisplayName("GroupCode(42) projects to codter = '42'")
    void groupCode_value_42_projects_to_codter_42() {
        assertThat(GroupCodeColumnTranslator.toColumn(GroupCode.create(42))).isEqualTo("42");
    }

    @Test
    @DisplayName("GroupCode(12345) projects to codter = '12345'")
    void groupCode_value_12345_projects_to_codter_12345() {
        assertThat(GroupCodeColumnTranslator.toColumn(GroupCode.create(12345))).isEqualTo("12345");
    }

    @Test
    @DisplayName("GroupCode null projects to codter = '' (standalone customer sentinel)")
    void null_groupCode_projects_to_empty_codter() {
        assertThat(GroupCodeColumnTranslator.toColumn(null)).isEqualTo("");
    }

    @Test
    @DisplayName("codter null collapses to GroupCode null (no group assigned)")
    void codter_null_collapses_to_null_groupCode() {
        assertThat(GroupCodeColumnTranslator.toDomain(null)).isNull();
    }

    @Test
    @DisplayName("codter '' (DDL default, standalone) collapses to GroupCode null")
    void codter_empty_collapses_to_null_groupCode() {
        assertThat(GroupCodeColumnTranslator.toDomain("")).isNull();
    }

    @Test
    @DisplayName("codter '0' collapses to GroupCode null (parsed <= 0 fallback)")
    void codter_zero_collapses_to_null_groupCode() {
        assertThat(GroupCodeColumnTranslator.toDomain("0")).isNull();
    }

    @Test
    @DisplayName("codter 'abc' (non-numeric) collapses to GroupCode null (NumberFormatException swallowed)")
    void codter_non_numeric_collapses_to_null_groupCode() {
        assertThat(GroupCodeColumnTranslator.toDomain("abc")).isNull();
    }

    @Test
    @DisplayName("codter '42' round-trips to GroupCode(42) — positive integer parses")
    void codter_42_round_trips_to_groupCode_42() {
        GroupCode result = GroupCodeColumnTranslator.toDomain("42");

        assertThat(result).isNotNull();
        assertThat(result.value()).isEqualTo(42);
    }

    @Test
    @DisplayName("GroupCode(42) round-trips through codter back to GroupCode(42) — full cycle")
    void groupCode_value_42_round_trips_through_codter() {
        String codter = GroupCodeColumnTranslator.toColumn(GroupCode.create(42));
        GroupCode back = GroupCodeColumnTranslator.toDomain(codter);

        assertThat(back).isNotNull();
        assertThat(back.value()).isEqualTo(42);
    }
}