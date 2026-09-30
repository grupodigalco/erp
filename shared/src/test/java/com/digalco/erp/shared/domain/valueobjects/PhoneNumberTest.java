package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhoneNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PhoneNumber}.
 * <p>
 * Mandatory composite VO: every sub-field is validated independently.
 * Tests cover valid triple-construction, country validation delegated
 * to {@link Country}, prefix format {@code ^\\+\\d{1,4}$}, and number
 * non-blankness.
 */
@DisplayName("PhoneNumber value object")
class PhoneNumberTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("Spanish phone {ES, '+34', '981123456'} is preserved verbatim")
        void spanish_preserved() {
            PhoneNumber p = PhoneNumber.create(new Country("ES"), "+34", "981123456");
            assertThat(p.country()).isEqualTo(new Country("ES"));
            assertThat(p.prefix()).isEqualTo("+34");
            assertThat(p.number()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("Italian phone {IT, '+39', '0612345678'} is preserved verbatim")
        void italian_preserved() {
            PhoneNumber p = PhoneNumber.create(new Country("IT"), "+39", "0612345678");
            assertThat(p.country()).isEqualTo(new Country("IT"));
            assertThat(p.prefix()).isEqualTo("+39");
            assertThat(p.number()).isEqualTo("0612345678");
        }

        @Test
        @DisplayName("Portuguese phone {PT, '+351', '212345678'} is preserved verbatim")
        void portuguese_preserved() {
            PhoneNumber p = PhoneNumber.create(new Country("PT"), "+351", "212345678");
            assertThat(p.country()).isEqualTo(new Country("PT"));
            assertThat(p.prefix()).isEqualTo("+351");
        }

        @Test
        @DisplayName("number with spaces and dashes is preserved verbatim (the adapter's concern)")
        void numberWithFormatting_preserved() {
            PhoneNumber p = PhoneNumber.create(new Country("ES"), "+34", "981-123-456");
            assertThat(p.number()).isEqualTo("981-123-456");
        }

        @Test
        @DisplayName("two instances with the same components are equal (record semantics)")
        void equality_byComponents() {
            PhoneNumber a = PhoneNumber.create(new Country("ES"), "+34", "981123456");
            PhoneNumber b = PhoneNumber.create(new Country("ES"), "+34", "981123456");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invalid country")
    class InvalidCountry {

        @Test
        @DisplayName("null country → InvalidPhoneNumberException(field=\"country\")")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> PhoneNumber.create(null, "+34", "981123456"))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("country"));
        }
    }

    @Nested
    @DisplayName("invalid prefix")
    class InvalidPrefix {

        @Test
        @DisplayName("null prefix → InvalidPhoneNumberException(field=\"prefix\")")
        void nullPrefix_rejected() {
            assertThatThrownBy(() -> PhoneNumber.create(new Country("ES"), null, "981123456"))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("prefix"));
        }

        @ParameterizedTest(name = "malformed prefix → rejected ({0})")
        @ValueSource(strings = {
                "34",        // missing leading '+'
                "+",         // no digits
                "+12345",    // too many digits (5)
                "abc",       // letters
                "+34a",      // trailing letter
                " +34",      // leading space (not allowed by regex)
                "+34 ",      // trailing space
                "ES+34"      // country mixed in
        })
        @DisplayName("format violation → InvalidPhoneNumberException(field=\"prefix\", reason=\"must match +<1-4 digits>\")")
        void invalidFormat_rejected(String candidate) {
            assertThatThrownBy(() -> PhoneNumber.create(new Country("ES"), candidate, "981123456"))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> {
                        InvalidPhoneNumberException exx = (InvalidPhoneNumberException) ex;
                        assertThat(exx.field()).isEqualTo("prefix");
                        assertThat(exx.reason()).contains("must match +<1-4 digits>");
                    });
        }
    }

    @Nested
    @DisplayName("invalid number")
    class InvalidNumber {

        @Test
        @DisplayName("null number → InvalidPhoneNumberException(field=\"number\")")
        void nullNumber_rejected() {
            assertThatThrownBy(() -> PhoneNumber.create(new Country("ES"), "+34", null))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("number"));
        }

        @ParameterizedTest(name = "blank number → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank number → InvalidPhoneNumberException(field=\"number\")")
        void blankNumber_rejected(String candidate) {
            assertThatThrownBy(() -> PhoneNumber.create(new Country("ES"), "+34", candidate))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .satisfies(ex -> assertThat(((InvalidPhoneNumberException) ex).field())
                            .isEqualTo("number"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PhoneNumber(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PhoneNumber(null, \"+34\", \"...\") accepts null country")
        void acceptsNullCountry() {
            PhoneNumber p = new PhoneNumber(null, "+34", "981123456");
            assertThat(p.country()).isNull();
            assertThat(p.prefix()).isEqualTo("+34");
            assertThat(p.number()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("new PhoneNumber(country, \"abc\", \"...\") accepts malformed prefix verbatim")
        void acceptsMalformedPrefix() {
            PhoneNumber p = new PhoneNumber(new Country("ES"), "abc", "981123456");
            assertThat(p.prefix()).isEqualTo("abc");
        }

        @Test
        @DisplayName("new PhoneNumber(country, \"+34\", null) accepts null number verbatim")
        void acceptsNullNumber() {
            PhoneNumber p = new PhoneNumber(new Country("ES"), "+34", null);
            assertThat(p.number()).isNull();
        }

        @Test
        @DisplayName("new PhoneNumber(country, \"+34\", \"\") accepts blank number verbatim")
        void acceptsBlankNumber() {
            PhoneNumber p = new PhoneNumber(new Country("ES"), "+34", "");
            assertThat(p.number()).isEmpty();
        }

        @Test
        @DisplayName("new PhoneNumber(null, null, null) accepts all-nulls verbatim")
        void acceptsAllNulls() {
            PhoneNumber p = new PhoneNumber(null, null, null);
            assertThat(p.country()).isNull();
            assertThat(p.prefix()).isNull();
            assertThat(p.number()).isNull();
        }
    }
}
