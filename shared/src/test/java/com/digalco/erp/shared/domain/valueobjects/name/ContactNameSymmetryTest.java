package com.digalco.erp.shared.domain.valueobjects.name;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ContactPersonFirstName / ContactPersonLastName symmetry")
class ContactNameSymmetryTest {

    @ParameterizedTest(name = "null / blank ({0}) → both factories reject")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("null and blank are rejected by BOTH factories, with their own fieldName")
    void bothFactoriesRejectNullAndBlank(String candidate) {
        assertThatThrownBy(() -> ContactPersonFirstName.create(candidate))
                .isInstanceOf(InvalidNameException.class)
                .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                        .isEqualTo("contactPersonFirstName"));

        assertThatThrownBy(() -> ContactPersonLastName.create(candidate))
                .isInstanceOf(InvalidNameException.class)
                .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                        .isEqualTo("contactPersonLastName"));
    }

    @Test
    @DisplayName("a non-blank value is accepted by BOTH factories and preserved verbatim")
    void bothFactoriesAcceptAndPreserveTheSameValue() {
        assertThat(ContactPersonFirstName.create("Juan").value()).isEqualTo("Juan");
        assertThat(ContactPersonLastName.create("Juan").value()).isEqualTo("Juan");
    }
}
