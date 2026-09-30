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
 * Unit tests for {@link PostalCode}.
 * <p>
 * Mandatory VO with the {@link com.digalco.erp.shared.domain.valueobjects.TradeName}
 * pattern: compact ctor rejects null and blank. Country-specific format
 * validation is intentionally NOT enforced here (it lives in the
 * adapter that talks to the external ERP).
 */
@DisplayName("PostalCode value object")
class PostalCodeTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("Spanish 5-digit postal code preserved verbatim")
        void spanish_preserved() {
            assertThat(new PostalCode("15010").value()).isEqualTo("15010");
        }

        @Test
        @DisplayName("Portuguese postal code with hyphen preserved verbatim")
        void portuguese_preserved() {
            assertThat(new PostalCode("4000-001").value()).isEqualTo("4000-001");
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            PostalCode a = PostalCode.create("15010");
            PostalCode b = PostalCode.create("15010");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidNameException(fieldName=\"postalCode\")")
        void null_rejected() {
            assertThatThrownBy(() -> PostalCode.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("postalCode"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank → InvalidNameException(fieldName=\"postalCode\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> PostalCode.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("postalCode"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PostalCode(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PostalCode(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new PostalCode(null).value()).isNull();
        }

        @ParameterizedTest(name = "new PostalCode(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t"})
        void acceptsBlank(String candidate) {
            assertThat(new PostalCode(candidate).value()).isEqualTo(candidate);
        }
    }
}
