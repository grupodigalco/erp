package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Apartment}.
 * <p>
 * Optional VO with NO domain invariants: null, blank and any string
 * are all accepted.
 */
@DisplayName("Apartment value object")
class ApartmentTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("single-letter 'E' is preserved verbatim")
        void singleLetter_preserved() {
            assertThat(Apartment.create("E").value()).isEqualTo("E");
        }

        @Test
        @DisplayName("door identifier 'Izq.' is preserved verbatim")
        void identifier_preserved() {
            assertThat(Apartment.create("Izq.").value()).isEqualTo("Izq.");
        }

        @ParameterizedTest(name = "blank value → accepted ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value is accepted (no domain invariant)")
        void blank_accepted(String candidate) {
            assertThat(Apartment.create(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("null → factory returns null")
        void null_returnsNull() {
            assertThat(Apartment.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            Apartment a = Apartment.create("A");
            Apartment b = Apartment.create("A");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new Apartment(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Apartment(null) wraps null in a non-null instance (bypass is permissive)")
        void acceptsNullAndWrapsIt() {
            Apartment a = new Apartment(null);
            assertThat(a).isNotNull();
            assertThat(a.value()).isNull();
        }

        @ParameterizedTest(name = "new Apartment(\"{0}\") succeeds and preserves verbatim")
        @ValueSource(strings = {"", "   ", "\t", "A", "Izq."})
        void acceptsAnything(String candidate) {
            assertThat(new Apartment(candidate).value()).isEqualTo(candidate);
        }
    }
}
