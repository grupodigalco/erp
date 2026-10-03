package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhoneNumberException;
import com.digalco.erp.shared.domain.exception.InvalidPhonePrefixException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link PhoneNumber} (post-ADR-011):
 * <ul>
 *   <li>{@code PhoneNumber.create(prefix, number)} builds a {@link PhonePrefix}
 *       internally; a {@code null}/blank prefix is preserved as {@code null}.</li>
 *   <li>{@code PhoneNumber.create(prefix, number)} rejects a {@code null}/blank
 *       subscriber number with {@link InvalidPhoneNumberException}.</li>
 *   <li>{@code PhoneNumber.create(prefix, number)} rejects a malformed
 *       (non-null, non-blank) prefix with {@link InvalidPhonePrefixException}.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT validate
 *       either field. See ADR-007.</li>
 * </ul>
 */
@DisplayName("PhoneNumber value object")
class PhoneNumberTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("create(String prefix, String number) accepts a valid E.164 prefix")
        void create_validPrefix() {
            PhoneNumber p = PhoneNumber.create("+34", "981123456");
            assertThat(p.prefix()).isEqualTo(PhonePrefix.create("+34"));
            assertThat(p.prefix().value()).isEqualTo("+34");
            assertThat(p.subscriberNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("create(String, String) accepts a null prefix (domestic mode)")
        void create_nullPrefix_accepted() {
            PhoneNumber p = PhoneNumber.create((String) null, "981123456");
            assertThat(p.prefix()).isNull();
            assertThat(p.subscriberNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("create(String, String) treats a blank prefix as null (domestic mode)")
        void create_blankPrefix_accepted() {
            PhoneNumber p = PhoneNumber.create("", "981123456");
            assertThat(p.prefix()).isNull();
            assertThat(p.subscriberNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("create(String, String) treats whitespace-only prefix as null")
        void create_whitespacePrefix_accepted() {
            PhoneNumber p = PhoneNumber.create("   ", "981123456");
            assertThat(p.prefix()).isNull();
        }

        @Test
        @DisplayName("create(PhonePrefix, String) accepts a pre-built prefix")
        void create_prebuiltPrefix() {
            PhoneNumber p = PhoneNumber.create(PhonePrefix.create("+39"), "0612345678");
            assertThat(p.prefix().value()).isEqualTo("+39");
            assertThat(p.subscriberNumber()).isEqualTo("0612345678");
        }

        @Test
        @DisplayName("create(PhonePrefix, String) accepts a null PhonePrefix")
        void create_nullPhonePrefix() {
            PhoneNumber p = PhoneNumber.create((PhonePrefix) null, "123");
            assertThat(p.prefix()).isNull();
        }

        @Test
        @DisplayName("subscriber number accepts arbitrary characters (verbatim)")
        void create_numberAcceptsArbitraryChars() {
            PhoneNumber p = PhoneNumber.create("+34", "981-123-456");
            assertThat(p.subscriberNumber()).isEqualTo("981-123-456");
        }

        @Test
        @DisplayName("two PhoneNumber instances with same prefix+number are equal (record semantics)")
        void equality() {
            PhoneNumber a = PhoneNumber.create("+34", "981123456");
            PhoneNumber b = PhoneNumber.create("+34", "981123456");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("null subscriber number throws InvalidPhoneNumberException")
        void nullNumber_throws() {
            assertThatThrownBy(() -> PhoneNumber.create("+34", null))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .hasFieldOrPropertyWithValue("field", "subscriberNumber");
        }

        @ParameterizedTest(name = "blank subscriber number \"{0}\" throws InvalidPhoneNumberException")
        @ValueSource(strings = {"", "   ", "\t"})
        void blankNumber_throws(String candidate) {
            assertThatThrownBy(() -> PhoneNumber.create("+34", candidate))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .hasFieldOrPropertyWithValue("field", "subscriberNumber");
        }

        @Test
        @DisplayName("malformed prefix (\"+abc\") throws InvalidPhonePrefixException")
        void malformedPrefix_throws() {
            assertThatThrownBy(() -> PhoneNumber.create("+abc", "981123456"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("malformed prefix (\"34\", missing +) throws InvalidPhonePrefixException")
        void missingPlusPrefix_throws() {
            assertThatThrownBy(() -> PhoneNumber.create("34", "981123456"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }
    }

    @Nested
    @DisplayName("value() y localNumber() — derivan el número internacional/local")
    class ValueAndLocalNumber {

        @Test
        @DisplayName("value() con prefix +34 y subscriber 981123456 → \"+34981123456\" (sin espacio)")
        void value_concatenaPrefijoYNumero() {
            PhoneNumber p = PhoneNumber.create("+34", "981123456");
            assertThat(p.value()).isEqualTo("+34981123456");
        }

        @Test
        @DisplayName("value() con prefix null (modo doméstico) → sólo el subscriberNumber")
        void value_sinPrefijoDevuelveSubscriber() {
            PhoneNumber p = PhoneNumber.create((String) null, "981123456");
            assertThat(p.value()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("value() con prefix no-nulo y subscriberNumber null → \"\"")
        void value_sinSubscriberDevuelveVacio() {
            PhoneNumber p = new PhoneNumber(PhonePrefix.create("+34"), null);
            assertThat(p.value()).isEqualTo("");
        }

        @Test
        @DisplayName("value() con ambos null → \"\"")
        void value_ambosNullDevuelveVacio() {
            PhoneNumber p = new PhoneNumber(null, null);
            assertThat(p.value()).isEqualTo("");
        }

        @Test
        @DisplayName("localNumber() ignora el prefix y devuelve siempre subscriberNumber tal cual")
        void localNumber_devuelveSubscriberVerbatim() {
            PhoneNumber conPrefijo = PhoneNumber.create("+34", "981123456");
            PhoneNumber sinPrefijo = PhoneNumber.create((String) null, "981123456");
            assertThat(conPrefijo.localNumber()).isEqualTo("981123456");
            assertThat(sinPrefijo.localNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("localNumber() devuelve null si subscriberNumber es null (no transforma)")
        void localNumber_nullSubscriberDevuelveNull() {
            PhoneNumber p = new PhoneNumber(PhonePrefix.create("+34"), null);
            assertThat(p.localNumber()).isNull();
        }
    }

    @Nested
    @DisplayName("bypass construction (new PhoneNumber(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PhoneNumber(null, number) succeeds — null prefix preserved")
        void bypass_nullPrefix() {
            PhoneNumber p = new PhoneNumber(null, "981123456");
            assertThat(p.prefix()).isNull();
            assertThat(p.subscriberNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("new PhoneNumber(prefix, null) succeeds — null number preserved")
        void bypass_nullNumber() {
            PhoneNumber p = new PhoneNumber(PhonePrefix.create("+34"), null);
            assertThat(p.prefix().value()).isEqualTo("+34");
            assertThat(p.subscriberNumber()).isNull();
        }

        @Test
        @DisplayName("new PhoneNumber accepts malformed prefix verbatim")
        void bypass_malformedPrefix() {
            PhonePrefix malformed = new PhonePrefix("abc");
            PhoneNumber p = new PhoneNumber(malformed, "123");
            assertThat(p.prefix().value()).isEqualTo("abc");
        }
    }
}