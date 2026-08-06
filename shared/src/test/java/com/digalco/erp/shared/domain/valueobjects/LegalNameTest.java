package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("LegalName value object")
class LegalNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical value is accepted verbatim")
        void typical_accepted() {
            LegalName name = new LegalName("ACME S.A.");
            assertThat(name.value()).isEqualTo("ACME S.A.");
        }

        @Test
        @DisplayName("single non-blank character is accepted")
        void singleChar_accepted() {
            LegalName name = new LegalName("X");
            assertThat(name.value()).isEqualTo("X");
        }

        @Test
        @DisplayName("name with leading/trailing spaces is kept verbatim (no trim)")
        void padded_keptVerbatim() {
            LegalName name = new LegalName("  ACME  ");
            assertThat(name.value()).isEqualTo("  ACME  ");
        }

        @Test
        @DisplayName("value is stored exactly as supplied — no normalization")
        void storedVerbatim() {
            String original = "Sociedad\tEspecial\nLine";
            LegalName name = new LegalName(original);
            assertThat(name.value()).isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidNameException with fieldName=legalName")
        void null_rejected() {
            assertThatThrownBy(() -> new LegalName(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("empty string throws InvalidNameException")
        void empty_rejected() {
            assertThatThrownBy(() -> new LegalName(""))
                    .isInstanceOf(InvalidNameException.class);
        }

        @ParameterizedTest(name = "whitespace-only value {0} is rejected")
        @ValueSource(strings = {" ", "   ", "\t", "\n", "\t \n"})
        @DisplayName("whitespace-only strings throw InvalidNameException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> new LegalName(input))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    @Test
    @DisplayName("Two LegalName instances with the same value are equal (record semantics)")
    void equality_byValue() {
        assertThat(new LegalName("ACME")).isEqualTo(new LegalName("ACME"));
        assertThat(new LegalName("ACME").hashCode()).isEqualTo(new LegalName("ACME").hashCode());
    }
}
