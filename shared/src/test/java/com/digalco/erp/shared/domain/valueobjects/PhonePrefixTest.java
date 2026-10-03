package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhonePrefixException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link PhonePrefix}:
 * <ul>
 *   <li>{@code PhonePrefix.create(value)} accepts non-null, trims,
 *       and requires format {@code ^\+\d{1,4}$}.</li>
 *   <li>Non-geographic codes ({@code +800}, {@code +808}) are accepted —
 *       the bridge does not validate geography.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT validate.
 *       See ADR-007.</li>
 * </ul>
 */
@DisplayName("PhonePrefix value object")
class PhonePrefixTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("E.164 prefix is accepted verbatim")
        void validPrefix_accepted() {
            assertThat(PhonePrefix.create("+34").value()).isEqualTo("+34");
            assertThat(PhonePrefix.create("+351").value()).isEqualTo("+351");
            assertThat(PhonePrefix.create("+1").value()).isEqualTo("+1");
            assertThat(PhonePrefix.create("+1234").value()).isEqualTo("+1234");
        }

        @Test
        @DisplayName("non-geographic codes are accepted (+800, +808)")
        void nonGeographicCodes_accepted() {
            assertThat(PhonePrefix.create("+800").value()).isEqualTo("+800");
            assertThat(PhonePrefix.create("+808").value()).isEqualTo("+808");
        }

        @Test
        @DisplayName("padded prefix is trimmed")
        void padded_trimmed() {
            assertThat(PhonePrefix.create("  +34  ").value()).isEqualTo("+34");
        }

        @Test
        @DisplayName("two PhonePrefix.create instances with the same canonical form are equal")
        void sameCanonicalForm_equal() {
            assertThat(PhonePrefix.create("+34")).isEqualTo(PhonePrefix.create("+34"));
            assertThat(PhonePrefix.create("+34")).isEqualTo(PhonePrefix.create("  +34  "));
            assertThat(PhonePrefix.create("+34").hashCode()).isEqualTo(PhonePrefix.create("  +34  ").hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("null throws InvalidPhonePrefixException")
        void null_rejected() {
            assertThatThrownBy(() -> PhonePrefix.create(null))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @ParameterizedTest(name = "blank input \"{0}\" is trimmed to empty then rejected")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank strings throw InvalidPhonePrefixException")
        void blank_rejected(String input) {
            assertThatThrownBy(() -> PhonePrefix.create(input))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("missing '+' is rejected")
        void missingPlus_rejected() {
            assertThatThrownBy(() -> PhonePrefix.create("34"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("non-digit characters are rejected")
        void nonDigit_rejected() {
            assertThatThrownBy(() -> PhonePrefix.create("+abc"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
            assertThatThrownBy(() -> PhonePrefix.create("+34a"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("more than 4 digits is rejected")
        void tooLong_rejected() {
            assertThatThrownBy(() -> PhonePrefix.create("+12345"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }

        @Test
        @DisplayName("zero digits after '+' is rejected")
        void zeroDigits_rejected() {
            assertThatThrownBy(() -> PhonePrefix.create("+"))
                    .isInstanceOf(InvalidPhonePrefixException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new PhonePrefix(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PhonePrefix(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new PhonePrefix(null).value()).isNull();
        }

        @Test
        @DisplayName("new PhonePrefix preserves verbatim — no trim, no validation")
        void preservesVerbatim() {
            assertThat(new PhonePrefix("  +34  ").value()).isEqualTo("  +34  ");
            assertThat(new PhonePrefix("+abc").value()).isEqualTo("+abc");
            assertThat(new PhonePrefix("+").value()).isEqualTo("+");
        }

        @Test
        @DisplayName("two distinct PhonePrefix instances are equal iff their values are equal (record equality)")
        void recordEquality() {
            assertThat(new PhonePrefix("+34")).isEqualTo(new PhonePrefix("+34"));
            assertThat(new PhonePrefix("+34")).isNotEqualTo(new PhonePrefix("+351"));
        }
    }
}