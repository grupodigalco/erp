package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidEmailException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Email}.
 * <p>
 * Mandatory VO with structural format validation:
 * {@code ^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$}. Tests cover typical valid
 * addresses, common malformed shapes (no {@code @}, no dot, leading
 * {@code @}, spaces), and the null/blank rejection paths.
 */
@DisplayName("Email value object")
class EmailTest {

    private static final String AT = "@";
    private static final String DOT = ".";

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("simple 'user' + AT + 'domain' + DOT + 'com' is accepted")
        void simple_accepted() {
            String email = "user" + AT + "example" + DOT + "com";
            assertThat(Email.create(email).value()).isEqualTo(email);
        }

        @Test
        @DisplayName("'user.name' + AT + 'sub.example' + DOT + 'co' is accepted")
        void withDotsAndSubdomain_accepted() {
            String email = "user.name" + AT + "sub.example" + DOT + "co";
            assertThat(Email.create(email).value()).isEqualTo(email);
        }

        @Test
        @DisplayName("plus-addressing 'user+tag' + AT + 'example' + DOT + 'com' is accepted")
        void plusAddressing_accepted() {
            String email = "user+tag" + AT + "example" + DOT + "com";
            assertThat(Email.create(email).value()).isEqualTo(email);
        }

        @Test
        @DisplayName("hyphenated local part 'first-last' + AT + 'example' + DOT + 'com' is accepted")
        void hyphenatedLocalPart_accepted() {
            String email = "first-last" + AT + "example" + DOT + "com";
            assertThat(Email.create(email).value()).isEqualTo(email);
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            String email = "user" + AT + "example" + DOT + "com";
            Email a = Email.create(email);
            Email b = Email.create(email);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidEmailException(reason=\"null\")")
        void null_rejected() {
            assertThatThrownBy(() -> Email.create(null))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("null"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank → InvalidEmailException(reason=\"blank\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> Email.create(candidate))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("blank"));
        }

        @Test
        @DisplayName("no @ sign → InvalidEmailException(reason=\"format\")")
        void noAtSign_rejected() {
            assertThatThrownBy(() -> Email.create("no-at-sign"))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("missing domain dot → InvalidEmailException(reason=\"format\")")
        void missingDot_rejected() {
            assertThatThrownBy(() -> Email.create("user" + AT + "example"))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("leading @ (no local part) → InvalidEmailException(reason=\"format\")")
        void leadingAt_rejected() {
            assertThatThrownBy(() -> Email.create(AT + "example" + DOT + "com"))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("two @ signs → InvalidEmailException(reason=\"format\")")
        void twoAtSigns_rejected() {
            assertThatThrownBy(() -> Email.create("user" + AT + AT + "example" + DOT + "com"))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }

        @Test
        @DisplayName("trailing dot in domain → InvalidEmailException(reason=\"format\")")
        void trailingDotInDomain_rejected() {
            assertThatThrownBy(() -> Email.create("user" + AT + "domain" + DOT))
                    .isInstanceOf(InvalidEmailException.class)
                    .satisfies(ex -> assertThat(((InvalidEmailException) ex).reason())
                            .isEqualTo("format"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new Email(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Email(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new Email(null).value()).isNull();
        }

        @ParameterizedTest(name = "new Email(\"{0}\") succeeds and preserves malformed verbatim")
        @ValueSource(strings = {"", "   ", "\t", "no-at-sign", "no-dot" + AT + "example", AT + "example" + DOT + "com"})
        void acceptsMalformed(String candidate) {
            assertThat(new Email(candidate).value()).isEqualTo(candidate);
        }
    }
}
