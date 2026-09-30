package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StreetNumber}.
 * <p>
 * Optional VO with NO domain invariants: null, blank and any string
 * (including free-form like {@code "12 bis"} or {@code "s/n"}) are all
 * accepted. Tests confirm the factory returns {@code null} for
 * {@code null} input and preserves non-null values verbatim.
 */
@DisplayName("StreetNumber value object")
class StreetNumberTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("simple number is preserved verbatim")
        void simple_preserved() {
            assertThat(StreetNumber.create("6").value()).isEqualTo("6");
        }

        @Test
        @DisplayName("free-form text '12 bis' is preserved verbatim (the Javadoc case)")
        void freeForm_preserved() {
            assertThat(StreetNumber.create("12 bis").value()).isEqualTo("12 bis");
        }

        @Test
        @DisplayName("'s/n' (sin número) is preserved verbatim")
        void sinNumero_preserved() {
            assertThat(StreetNumber.create("s/n").value()).isEqualTo("s/n");
        }

        @ParameterizedTest(name = "blank value → accepted ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value is accepted (no domain invariant)")
        void blank_accepted(String candidate) {
            assertThat(StreetNumber.create(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("null → factory returns null")
        void null_returnsNull() {
            assertThat(StreetNumber.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            StreetNumber a = StreetNumber.create("6");
            StreetNumber b = StreetNumber.create("6");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new StreetNumber(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new StreetNumber(null) wraps null in a non-null instance (bypass is permissive)")
        void acceptsNullAndWrapsIt() {
            StreetNumber n = new StreetNumber(null);
            assertThat(n).isNotNull();
            assertThat(n.value()).isNull();
        }

        @ParameterizedTest(name = "new StreetNumber(\"{0}\") succeeds and preserves verbatim")
        @ValueSource(strings = {"", "   ", "\t", "12 bis", "s/n"})
        void acceptsAnything(String candidate) {
            assertThat(new StreetNumber(candidate).value()).isEqualTo(candidate);
        }
    }
}
