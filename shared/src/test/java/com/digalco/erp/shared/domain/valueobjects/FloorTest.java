package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Floor}.
 * <p>
 * Optional VO with NO domain invariants: null, blank and any string
 * are all accepted.
 */
@DisplayName("Floor value object")
class FloorTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical '4º' is preserved verbatim")
        void typical_preserved() {
            assertThat(Floor.create("4º").value()).isEqualTo("4º");
        }

        @Test
        @DisplayName("English '1st' is preserved verbatim")
        void english_preserved() {
            assertThat(Floor.create("1st").value()).isEqualTo("1st");
        }

        @ParameterizedTest(name = "blank value → accepted ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value is accepted (no domain invariant)")
        void blank_accepted(String candidate) {
            assertThat(Floor.create(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("null → factory returns null")
        void null_returnsNull() {
            assertThat(Floor.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            Floor a = Floor.create("4º");
            Floor b = Floor.create("4º");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new Floor(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Floor(null) wraps null in a non-null instance (bypass is permissive)")
        void acceptsNullAndWrapsIt() {
            Floor f = new Floor(null);
            assertThat(f).isNotNull();
            assertThat(f.value()).isNull();
        }

        @ParameterizedTest(name = "new Floor(\"{0}\") succeeds and preserves verbatim")
        @ValueSource(strings = {"", "   ", "\t", "4º", "1st"})
        void acceptsAnything(String candidate) {
            assertThat(new Floor(candidate).value()).isEqualTo(candidate);
        }
    }
}
