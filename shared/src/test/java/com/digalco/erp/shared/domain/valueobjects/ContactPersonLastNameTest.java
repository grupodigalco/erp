package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ContactPersonLastName}.
 * <p>
 * Mandatory VO with a subtle invariant: the field must be <em>present</em>
 * (non-null) but blank is explicitly allowed. Tests cover both the
 * null-rejection and the blank-acceptance paths.
 */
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

        @ParameterizedTest(name = "blank value → accepted ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value is accepted (only null rejected)")
        void blank_accepted(String candidate) {
            assertThat(ContactPersonLastName.create(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            ContactPersonLastName a = ContactPersonLastName.create("García");
            ContactPersonLastName b = ContactPersonLastName.create("García");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two instances with different blank values are NOT equal (each blank is its own value)")
        void inequality_byDifferentBlanks() {
            assertThat(ContactPersonLastName.create(""))
                    .isNotEqualTo(ContactPersonLastName.create("   "));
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
