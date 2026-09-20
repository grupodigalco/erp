package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatRegimeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link VatRegime}.
 * <p>
 * The VO enforces two invariants:
 * <ol>
 *   <li>The {@code code} is either {@code null} or matches
 *       {@code [A-Z0-9]{2}} (exactly two alphanumeric uppercase characters).
 *   </li>
 *   <li>When non-null, two {@code VatRegime} instances with the same code are
 *       equal (record semantics).
 *   </li>
 * </ol>
 * The nullable invariant mirrors the Javadoc on
 * {@code CustomerIdentification.vatRegime} (the field is optional by design).
 */
@DisplayName("VatRegime value object")
class VatRegimeTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("two alphanumeric uppercase chars are accepted (R1, 01, AB, X9)")
        void alphanumericUpper_accepted() {
            assertThat(VatRegime.of("R1").code()).isEqualTo("R1");
            assertThat(VatRegime.of("01").code()).isEqualTo("01");
            assertThat(VatRegime.of("AB").code()).isEqualTo("AB");
            assertThat(VatRegime.of("X9").code()).isEqualTo("X9");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(VatRegime.of(null)).isNull();
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "length != 2 → rejected ({0})")
        @ValueSource(strings = {"", " ", "R", "R12", "R123", "    "})
        @DisplayName("length must be exactly 2 chars (or null)")
        void wrongLength_rejected(String candidate) {
            assertThatThrownBy(() -> VatRegime.of(candidate))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }

        @ParameterizedTest(name = "non-uppercase alphanumeric → rejected ({0})")
        @ValueSource(strings = {"r1", "ab", "R!", "R.", "R ", " 1", "Á1", "ñ1"})
        @DisplayName("only [A-Z0-9] is allowed")
        void nonAlphanumericUpper_rejected(String candidate) {
            assertThatThrownBy(() -> VatRegime.of(candidate))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two VatRegime with the same code are equal")
        void equality_byCode() {
            VatRegime a = VatRegime.of("R1");
            VatRegime b = VatRegime.of("R1");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two VatRegime with different codes are not equal")
        void inequality_byCode() {
            assertThat(VatRegime.of("R1")).isNotEqualTo(VatRegime.of("R2"));
        }
    }
}