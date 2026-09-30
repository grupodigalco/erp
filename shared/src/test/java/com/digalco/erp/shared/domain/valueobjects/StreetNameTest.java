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
 * Unit tests for {@link StreetName}.
 * <p>
 * Mandatory VO with the {@link com.digalco.erp.shared.domain.valueobjects.TradeName}
 * pattern: compact ctor rejects null and blank.
 */
@DisplayName("StreetName value object")
class StreetNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(new StreetName("Río Condomiñas").value()).isEqualTo("Río Condomiñas");
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            StreetName a = StreetName.create("Mayor");
            StreetName b = StreetName.create("Mayor");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidNameException(fieldName=\"streetName\")")
        void null_rejected() {
            assertThatThrownBy(() -> StreetName.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("streetName"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        @DisplayName("blank → InvalidNameException(fieldName=\"streetName\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> StreetName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("streetName"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new StreetName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new StreetName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new StreetName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new StreetName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        void acceptsBlank(String candidate) {
            assertThat(new StreetName(candidate).value()).isEqualTo(candidate);
        }
    }
}
