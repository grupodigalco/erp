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
 * Unit tests for {@link City}.
 * <p>
 * Mandatory VO with the {@link com.digalco.erp.shared.domain.valueobjects.TradeName}
 * pattern: compact ctor rejects null and blank.
 */
@DisplayName("City value object")
class CityTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(new City("A Coruña").value()).isEqualTo("A Coruña");
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            City a = City.create("Madrid");
            City b = City.create("Madrid");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("null → InvalidNameException(fieldName=\"city\")")
        void null_rejected() {
            assertThatThrownBy(() -> City.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("city"));
        }

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank → InvalidNameException(fieldName=\"city\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> City.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("city"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new City(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new City(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new City(null).value()).isNull();
        }

        @ParameterizedTest(name = "new City(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t"})
        void acceptsBlank(String candidate) {
            assertThat(new City(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("new City preserves verbatim — no trim, no case change")
        void preservesVerbatim() {
            assertThat(new City("  cóRdoBa  ").value()).isEqualTo("  cóRdoBa  ");
        }
    }
}
