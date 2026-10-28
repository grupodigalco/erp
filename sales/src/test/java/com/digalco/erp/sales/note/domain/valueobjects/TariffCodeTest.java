package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("TariffCode value object")
class TariffCodeTest {

    @Test
    @DisplayName("create sanitises the raw code removing blanks dots and dashes")
    void create_sanitises_the_raw_code_removing_blanks_dots_and_dashes() {
        assertThat(TariffCode.create(" 84.12-a ").code()).isEqualTo("8412A");
    }

    @Test
    @DisplayName("create with an empty code is rejected")
    void create_with_an_empty_code_is_rejected() {
        assertThatThrownBy(() -> TariffCode.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("create with a null code is rejected")
    void create_with_a_null_code_is_rejected() {
        assertThatThrownBy(() -> TariffCode.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    @DisplayName("create with a code longer than twelve characters is rejected")
    void create_with_a_code_longer_than_twelve_characters_is_rejected() {
        assertThatThrownBy(() -> TariffCode.create("A".repeat(13)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not exceed 12 characters");
    }

    @Test
    @DisplayName("create with a non alphanumeric code is rejected")
    void create_with_a_non_alphanumeric_code_is_rejected() {
        assertThatThrownBy(() -> TariffCode.create("84/12"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("alphanumeric");
    }

    @Test
    @DisplayName("find with a valid raw code returns the sanitised code")
    void find_with_a_valid_raw_code_returns_the_sanitised_code() {
        assertThat(TariffCode.find("84.12")).contains(TariffCode.create("8412"));
    }

    @Test
    @DisplayName("find with a blank raw code returns an empty optional")
    void find_with_a_blank_raw_code_returns_an_empty_optional() {
        assertThat(TariffCode.find("  - . ")).isEmpty();
    }

    @Test
    @DisplayName("find with a null raw code returns an empty optional")
    void find_with_a_null_raw_code_returns_an_empty_optional() {
        assertThat(TariffCode.find(null)).isEmpty();
    }
}
