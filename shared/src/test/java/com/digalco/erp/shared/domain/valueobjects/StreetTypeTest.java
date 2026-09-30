package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StreetType}.
 * <p>
 * Optional VO with NO domain invariants: null, blank and any string
 * are all accepted. Tests confirm the factory returns {@code null} for
 * {@code null} input, preserves non-null values verbatim, and accepts
 * blank strings.
 */
@DisplayName("StreetType value object")
class StreetTypeTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-null value is preserved verbatim")
        void nonNull_preserved() {
            assertThat(StreetType.create("CL").value()).isEqualTo("CL");
        }

        @ParameterizedTest(name = "blank value → accepted ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value is accepted (no domain invariant)")
        void blank_accepted(String candidate) {
            assertThat(StreetType.create(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("null → factory returns null")
        void null_returnsNull() {
            assertThat(StreetType.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            StreetType a = StreetType.create("PZ");
            StreetType b = StreetType.create("PZ");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two null instances are equal (both null)")
        void twoNulls_equal() {
            assertThat(StreetType.create(null)).isEqualTo(StreetType.create(null));
        }
    }

    @Nested
    @DisplayName("bypass construction (new StreetType(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new StreetType(null) wraps null in a non-null instance (bypass is permissive)")
        void acceptsNullAndWrapsIt() {
            StreetType t = new StreetType(null);
            assertThat(t).isNotNull();
            assertThat(t.value()).isNull();
        }

        @ParameterizedTest(name = "new StreetType(\"{0}\") succeeds and preserves verbatim")
        @ValueSource(strings = {"", "   ", "\t", "anything"})
        void acceptsAnything(String candidate) {
            assertThat(new StreetType(candidate).value()).isEqualTo(candidate);
        }
    }
}
