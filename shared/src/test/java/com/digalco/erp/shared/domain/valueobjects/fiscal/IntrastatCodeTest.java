package com.digalco.erp.shared.domain.valueobjects.fiscal;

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
    @DisplayName("create with an eight digit heading keeps the value")
    void create_with_eight_digit_heading_keeps_the_value() {
        assertThat(IntrastatCode.create("12345678").value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("create with a four digit heading keeps the value")
    void create_with_four_digit_heading_keeps_the_value() {
        assertThat(IntrastatCode.create("8471").value()).isEqualTo("8471");
    }

    @Test
    @DisplayName("create with a six digit heading keeps the value")
    void create_with_six_digit_heading_keeps_the_value() {
        assertThat(IntrastatCode.create("847130").value()).isEqualTo("847130");
    }

    @Test
    @DisplayName("create with an alphanumeric heading keeps the value")
    void create_with_alphanumeric_heading_keeps_the_value() {
        assertThat(IntrastatCode.create("8412A").value()).isEqualTo("8412A");
    }

    @Test
    @DisplayName("create normalises the raw heading removing blanks dots and dashes")
    void create_normalises_the_raw_heading_removing_blanks_dots_and_dashes() {
        assertThat(IntrastatCode.create(" 84.12-a ").value()).isEqualTo("8412A");
    }

    @Test
    @DisplayName("create trims the raw heading")
    void create_trims_the_raw_heading() {
        assertThat(IntrastatCode.create(" 12345678 ").value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("create with a heading without any digit is rejected")
    void create_with_a_heading_without_any_digit_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create("ABC"))
                .isInstanceOf(InvalidIntrastatCodeException.class)
                .hasMessage("Invalid intrastat code 'ABC': must be '1', '2', eight digits or an ASCII alphanumeric heading of at most 12 characters with a digit");
    }

    @Test
    @DisplayName("create with a non alphanumeric heading is rejected")
    void create_with_a_non_alphanumeric_heading_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create("84/12"))
                .isInstanceOf(InvalidIntrastatCodeException.class)
                .hasMessage("Invalid intrastat code '84/12': must be '1', '2', eight digits or an ASCII alphanumeric heading of at most 12 characters with a digit");
    }

    @Test
    @DisplayName("create with a heading longer than twelve characters is rejected")
    void create_with_a_heading_longer_than_twelve_characters_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create("A".repeat(12) + "1"))
                .isInstanceOf(InvalidIntrastatCodeException.class);
    }

    @Test
    @DisplayName("create with a null heading is rejected")
    void create_with_a_null_heading_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create(null))
                .isInstanceOf(InvalidIntrastatCodeException.class);
    }

    @Test
    @DisplayName("create with an empty heading is rejected")
    void create_with_an_empty_heading_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create(""))
                .isInstanceOf(InvalidIntrastatCodeException.class);
    }

    @Test
    @DisplayName("find with a null heading returns an empty optional")
    void find_with_a_null_heading_returns_an_empty_optional() {
        assertThat(IntrastatCode.find(null)).isEmpty();
    }

    @Test
    @DisplayName("create with non ASCII digits is rejected")
    void create_with_non_ascii_digits_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create("\u0668\u0664\u0667\u0661"))
                .isInstanceOf(InvalidIntrastatCodeException.class);
    }

    @Test
    @DisplayName("create with a non ASCII letter is rejected")
    void create_with_a_non_ascii_letter_is_rejected() {
        assertThatThrownBy(() -> IntrastatCode.create("A\u00D11"))
                .isInstanceOf(InvalidIntrastatCodeException.class);
    }

    @Test
    @DisplayName("find with non ASCII digits returns an empty optional")
    void find_with_non_ascii_digits_returns_an_empty_optional() {
        assertThat(IntrastatCode.find("\u0668\u0664\u0667\u0661")).isEmpty();
    }

    @Test
    @DisplayName("create with the ASCII headings keeps the value")
    void create_with_the_ascii_headings_keeps_the_value() {
        assertThat(IntrastatCode.create("8471").value()).isEqualTo("8471");
        assertThat(IntrastatCode.create("8412A").value()).isEqualTo("8412A");
        assertThat(IntrastatCode.create("12345678").value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("find with an empty heading returns an empty optional")
    void find_with_an_empty_heading_returns_an_empty_optional() {
        assertThat(IntrastatCode.find("")).isEmpty();
    }

    @Test
    @DisplayName("find with a heading without any digit returns an empty optional")
    void find_with_a_heading_without_any_digit_returns_an_empty_optional() {
        assertThat(IntrastatCode.find("ABC")).isEmpty();
    }

    @Test
    @DisplayName("find with an eight digit heading returns the heading")
    void find_with_an_eight_digit_heading_returns_the_heading() {
        assertThat(IntrastatCode.find("12345678")).contains(IntrastatCode.create("12345678"));
    }

    @Test
    @DisplayName("find normalises the raw heading")
    void find_normalises_the_raw_heading() {
        assertThat(IntrastatCode.find("84.12")).contains(IntrastatCode.create("8412"));
    }

    @Test
    @DisplayName("canonical constructor accepts null without validating")
    void canonical_constructor_accepts_null_without_validating() {
        assertThat(new IntrastatCode(null).value()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts an invalid heading without validating")
    void canonical_constructor_accepts_an_invalid_heading_without_validating() {
        assertThat(new IntrastatCode("nope").value()).isEqualTo("nope");
    }
}
