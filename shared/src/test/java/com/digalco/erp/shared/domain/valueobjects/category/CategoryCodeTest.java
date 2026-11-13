package com.digalco.erp.shared.domain.valueobjects.category;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CategoryCode (the Wingest familia key)")
class CategoryCodeTest {

    @Test
    @DisplayName("create with a blank code is rejected")
    void create_with_a_blank_code_is_rejected() {
        assertThatThrownBy(() -> CategoryCode.create("   "))
                .isInstanceOf(InvalidCategoryCodeException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with a null code is rejected")
    void create_with_a_null_code_is_rejected() {
        assertThatThrownBy(() -> CategoryCode.create(null))
                .isInstanceOf(InvalidCategoryCodeException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with a code longer than five characters is rejected")
    void create_with_a_code_longer_than_five_characters_is_rejected() {
        assertThatThrownBy(() -> CategoryCode.create("000070"))
                .isInstanceOf(InvalidCategoryCodeException.class)
                .hasMessageContaining("must not be longer than 5");
    }

    @Test
    @DisplayName("create with a valid five character code returns the code")
    void create_with_a_valid_five_character_code_returns_the_code() {
        CategoryCode code = CategoryCode.create("00007");

        assertThat(code.value()).isEqualTo("00007");
    }

    @Test
    @DisplayName("the canonical constructor rehydrates a persisted legacy code without throwing")
    void the_canonical_constructor_rehydrates_a_persisted_legacy_code_without_throwing() {
        assertThatCode(() -> new CategoryCode("7"))
                .doesNotThrowAnyException();
        assertThat(new CategoryCode("7").value()).isEqualTo("7");
    }
}
