package com.digalco.erp.shared.domain.valueobjects.contact;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        @DisplayName("subscriber number at max length (15 chars) is accepted")
        void create_subscriberNumberAtMaxLength_accepted() {
            String atMaxLength = "1".repeat(PhoneNumber.MAX_SUBSCRIBER_LENGTH);
            PhoneNumber p = PhoneNumber.create("+34", atMaxLength);
            assertThat(p.subscriberNumber()).hasSize(PhoneNumber.MAX_SUBSCRIBER_LENGTH);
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

        @Test
        @DisplayName("subscriber number exceeding 15 chars throws InvalidPhoneNumberException")
        void subscriberNumber_exceedingMaxLength_throws() {
            String overLength = "1".repeat(16);
            assertThatThrownBy(() -> PhoneNumber.create("+34", overLength))
                    .isInstanceOf(InvalidPhoneNumberException.class)
                    .hasFieldOrPropertyWithValue("field", "subscriberNumber");
        }
    }

    @Nested
    @DisplayName("value() and localNumber() — derive the international/local number")
    class ValueAndLocalNumber {

        @Test
        @DisplayName("value() with prefix +34 and subscriber 981123456 → \"+34981123456\" (no space)")
        void value_concatenatesPrefixAndNumber() {
            PhoneNumber p = PhoneNumber.create("+34", "981123456");
            assertThat(p.value()).isEqualTo("+34981123456");
        }

        @Test
        @DisplayName("value() with a null prefix (domestic mode) → only the subscriberNumber")
        void value_withoutPrefixReturnsSubscriber() {
            PhoneNumber p = PhoneNumber.create((String) null, "981123456");
            assertThat(p.value()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("value() with a non-null prefix and a null subscriberNumber → \"\"")
        void value_withoutSubscriberReturnsEmpty() {
            PhoneNumber p = new PhoneNumber(PhonePrefix.create("+34"), null);
            assertThat(p.value()).isEqualTo("");
        }

        @Test
        @DisplayName("value() with both null → \"\"")
        void value_bothNullReturnsEmpty() {
            PhoneNumber p = new PhoneNumber(null, null);
            assertThat(p.value()).isEqualTo("");
        }

        @Test
        @DisplayName("localNumber() ignores the prefix and always returns the subscriberNumber verbatim")
        void localNumber_returnsSubscriberVerbatim() {
            PhoneNumber withPrefix = PhoneNumber.create("+34", "981123456");
            PhoneNumber withoutPrefix = PhoneNumber.create((String) null, "981123456");
            assertThat(withPrefix.localNumber()).isEqualTo("981123456");
            assertThat(withoutPrefix.localNumber()).isEqualTo("981123456");
        }

        @Test
        @DisplayName("localNumber() returns null when subscriberNumber is null (no transformation)")
        void localNumber_nullSubscriberReturnsNull() {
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