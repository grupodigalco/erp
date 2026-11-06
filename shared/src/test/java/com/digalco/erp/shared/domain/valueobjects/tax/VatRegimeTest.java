package com.digalco.erp.shared.domain.valueobjects.tax;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    @DisplayName("case normalisation")
    class CaseNormalisation {

        @Test
        @DisplayName("a lowercase code is accepted and normalised to uppercase (r1 → R1)")
        void lowercaseCode_normalisedToUppercase() {
            assertThat(VatRegime.of("r1").code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("a lowercase alphabetic code is accepted and normalised to uppercase (ab → AB)")
        void lowercaseAlphabeticCode_normalisedToUppercase() {
            assertThat(VatRegime.of("ab").code()).isEqualTo("AB");
        }

        @Test
        @DisplayName("surrounding whitespace is trimmed before the shape is checked ( r1 → R1)")
        void surroundingWhitespace_trimmed() {
            assertThat(VatRegime.of("  r1  ").code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("a lowercase code and its uppercase form are the same value object")
        void lowercaseCode_equalsItsUppercaseForm() {
            assertThat(VatRegime.of("r1")).isEqualTo(VatRegime.of("R1"));
            assertThat(VatRegime.of("r1").hashCode()).isEqualTo(VatRegime.of("R1").hashCode());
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

        @ParameterizedTest(name = "non-alphanumeric → rejected ({0})")
        @ValueSource(strings = {"R!", "R.", "Á1", "ñ1", "R 1"})
        @DisplayName("only [A-Z0-9] is allowed once the case is normalised")
        void nonAlphanumeric_rejected(String candidate) {
            assertThatThrownBy(() -> VatRegime.of(candidate))
                    .isInstanceOf(InvalidVatRegimeException.class);
        }
    }

    @Nested
    @DisplayName("tolerant read path")
    class TolerantReadPath {

        @Test
        @DisplayName("findByCode(null) is empty (the field is optional)")
        void findByCode_null_empty() {
            assertThat(VatRegime.findByCode(null)).isEmpty();
        }

        @Test
        @DisplayName("findByCode('r1') yields the canonical VatRegime 'R1'")
        void findByCode_lowercase_yieldsCanonical() {
            assertThat(VatRegime.findByCode("r1")).contains(VatRegime.of("R1"));
        }

        @Test
        @DisplayName("findByCode('R') is empty (a malformed code means absent, never an exception)")
        void findByCode_malformed_empty() {
            assertThat(VatRegime.findByCode("R")).isEmpty();
        }

        @ParameterizedTest(name = "findByCode(\"{0}\") is empty")
        @ValueSource(strings = {"", " ", "R12", "R!", "R 1"})
        @DisplayName("findByCode never throws on an unusable code")
        void findByCode_unusableCode_empty(String candidate) {
            assertThat(VatRegime.findByCode(candidate)).isEmpty();
        }

        @Test
        @DisplayName("findByCode('AB') yields the canonical VatRegime 'AB'")
        void findByCode_validCode_yieldsCanonical() {
            Optional<VatRegime> found = VatRegime.findByCode("AB");
            assertThat(found).isPresent();
            assertThat(found.get().code()).isEqualTo("AB");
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
