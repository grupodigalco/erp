package com.digalco.erp.shared.domain.valueobjects.name;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ContactPersonLastName value object")
class ContactPersonLastNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(new ContactPersonLastName("Pérez").value()).isEqualTo("Pérez");
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            ContactPersonLastName a = ContactPersonLastName.create("García");
            ContactPersonLastName b = ContactPersonLastName.create("García");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidNameException(fieldName=\"contactPersonLastName\")")
        void null_rejected() {
            assertThatThrownBy(() -> ContactPersonLastName.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonLastName"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank → InvalidNameException(fieldName=\"contactPersonLastName\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> ContactPersonLastName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonLastName"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new ContactPersonLastName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new ContactPersonLastName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new ContactPersonLastName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new ContactPersonLastName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t"})
        void acceptsBlank(String candidate) {
            assertThat(new ContactPersonLastName(candidate).value()).isEqualTo(candidate);
        }
    }
}
