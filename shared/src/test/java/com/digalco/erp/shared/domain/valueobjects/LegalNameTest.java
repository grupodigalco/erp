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
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("typical value is accepted verbatim")
        void typical_accepted() {
            assertThat(LegalName.create("ACME S.A.").value()).isEqualTo("ACME S.A.");
        }

        @Test
        @DisplayName("single non-blank character is accepted")
        void singleChar_accepted() {
            assertThat(LegalName.create("X").value()).isEqualTo("X");
        }

        @Test
        @DisplayName("name with leading/trailing spaces is kept verbatim (no trim)")
        void padded_keptVerbatim() {
            assertThat(LegalName.create("  ACME  ").value()).isEqualTo("  ACME  ");
        }

        @Test
        @DisplayName("value is stored exactly as supplied — no normalization")
        void storedVerbatim() {
            String original = "Sociedad\tEspecial\nLine";
            assertThat(LegalName.create(original).value()).isEqualTo(original);
        }

        @Test
        @DisplayName("null throws InvalidNameException with fieldName=legalName")
        void null_rejected() {
            assertThatThrownBy(() -> LegalName.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("empty string throws InvalidNameException")
        void empty_rejected() {
            assertThatThrownBy(() -> LegalName.create(""))
                    .isInstanceOf(InvalidNameException.class);
        }

        @ParameterizedTest(name = "whitespace-only value {0} is rejected")
        @ValueSource(strings = {" ", "   ", "\t", "\n", "\t \n"})
        @DisplayName("whitespace-only strings throw InvalidNameException")
        void whitespaceOnly_rejected(String input) {
            assertThatThrownBy(() -> LegalName.create(input))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("Two LegalName instances with the same value are equal (record semantics)")
        void equality_byValue() {
            assertThat(LegalName.create("ACME")).isEqualTo(LegalName.create("ACME"));
            assertThat(LegalName.create("ACME").hashCode()).isEqualTo(LegalName.create("ACME").hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new LegalName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new LegalName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new LegalName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new LegalName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        void acceptsBlank(String candidate) {
            assertThat(new LegalName(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("new LegalName preserves verbatim — no trim, no normalization")
        void preservesVerbatim() {
            assertThat(new LegalName("  ACME  ").value()).isEqualTo("  ACME  ");
        }
    }
}