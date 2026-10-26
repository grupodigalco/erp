package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidIntrastatCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("IntrastatCode value object")
class IntrastatCodeTest {

    @Test
    @DisplayName("create with the no customs code keeps the value")
    void create_with_no_customs_code_keeps_the_value() {
        assertThat(IntrastatCode.create(IntrastatCode.NO_CUSTOMS).value()).isEqualTo("1");
    }

    @Test
    @DisplayName("create with the not applicable code keeps the value")
    void create_with_not_applicable_code_keeps_the_value() {
        assertThat(IntrastatCode.create(IntrastatCode.NOT_APPLICABLE).value()).isEqualTo("2");
    }

    @Test
    @DisplayName("create with an eight digit code keeps the value")
    void create_with_eight_digit_code_keeps_the_value() {
        assertThat(IntrastatCode.create("12345678").value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("create with null value falls back to the no customs code")
    void create_with_null_value_falls_back_to_the_no_customs_code() {
        assertThat(IntrastatCode.create(null).value()).isEqualTo("1");
    }

    @Test
    @DisplayName("create with blank value falls back to the no customs code")
    void create_with_blank_value_falls_back_to_the_no_customs_code() {
        assertThat(IntrastatCode.create("  ").value()).isEqualTo("1");
    }

    @Test
    @DisplayName("create with a code that is neither sentinel nor eight digits throws InvalidIntrastatCodeException")
    void create_with_invalid_code_throws_invalid_intrastat_code_exception() {
        assertThatThrownBy(() -> IntrastatCode.create("123"))
                .isInstanceOf(InvalidIntrastatCodeException.class)
                .hasMessage("Invalid intrastat code '123': must be '1', '2' or eight digits");
    }

    @Test
    @DisplayName("create with a non numeric eight character code throws InvalidIntrastatCodeException")
    void create_with_non_numeric_eight_character_code_throws_invalid_intrastat_code_exception() {
        assertThatThrownBy(() -> IntrastatCode.create("1234567X"))
                .isInstanceOf(InvalidIntrastatCodeException.class)
                .hasMessage("Invalid intrastat code '1234567X': must be '1', '2' or eight digits");
    }

    @Test
    @DisplayName("canonical constructor accepts null without validating")
    void canonical_constructor_accepts_null_without_validating() {
        assertThat(new IntrastatCode(null).value()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts an invalid code without validating")
    void canonical_constructor_accepts_invalid_code_without_validating() {
        assertThat(new IntrastatCode("nope").value()).isEqualTo("nope");
    }
}
