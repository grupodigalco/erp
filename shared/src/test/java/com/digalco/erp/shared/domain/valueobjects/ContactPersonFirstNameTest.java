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
 * Unit tests for {@link ContactPersonFirstName}.
 * <p>
 * Mandatory VO with the {@link com.digalco.erp.shared.domain.valueobjects.TradeName}
 * pattern: compact ctor rejects {@code null} and blank strings.
 */
@DisplayName("ContactPersonFirstName value object")
class ContactPersonFirstNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(new ContactPersonFirstName("Juan").value()).isEqualTo("Juan");
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            ContactPersonFirstName a = ContactPersonFirstName.create("Ana");
            ContactPersonFirstName b = ContactPersonFirstName.create("Ana");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void null_rejected() {
            assertThatThrownBy(() -> ContactPersonFirstName.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank → InvalidNameException(fieldName=\"contactPersonFirstName\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> ContactPersonFirstName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("contactPersonFirstName"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new ContactPersonFirstName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new ContactPersonFirstName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new ContactPersonFirstName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new ContactPersonFirstName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t"})
        void acceptsBlank(String candidate) {
            assertThat(new ContactPersonFirstName(candidate).value()).isEqualTo(candidate);
        }
    }
}
