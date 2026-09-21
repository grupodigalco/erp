package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link Poblacion} (design §4.4 / §4.5): the four
 * components must all be non-null. No additional invariant — {@link Poblacion}
 * is a read-only projection, not an aggregate root.
 */
@DisplayName("Poblacion value object")
class PoblacionTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("round-trips a fully-populated projection")
        void roundTrip() {
            PostalCode codpos = new PostalCode("15165");
            Pais pais = new Pais("ESP");
            Poblacion p = new Poblacion(codpos, "A Coruña", "A Coruña", pais);

            assertThat(p.codpos()).isEqualTo(codpos);
            assertThat(p.poblacion()).isEqualTo("A Coruña");
            assertThat(p.provincia()).isEqualTo("A Coruña");
            assertThat(p.pais()).isEqualTo(pais);
        }

        @Test
        @DisplayName("record equality holds across identical inputs")
        void equality_byValue() {
            Poblacion a = new Poblacion(new PostalCode("15165"), "A Coruña", "A Coruña", new Pais("ESP"));
            Poblacion b = new Poblacion(new PostalCode("15165"), "A Coruña", "A Coruña", new Pais("ESP"));

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("postal code and country are auto-normalised by their VOs (trim + upper-case)")
        void components_autoNormalised() {
            Poblacion p = new Poblacion(new PostalCode("  15165  "), "A Coruña", "A Coruña", new Pais("esp"));

            assertThat(p.codpos().value()).isEqualTo("15165");
            assertThat(p.pais().value()).isEqualTo("ESP");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null codpos throws NullPointerException")
        void nullCodpos_rejected() {
            assertThatThrownBy(() -> new Poblacion(null, "city", "prov", new Pais("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null poblacion throws NullPointerException")
        void nullPoblacion_rejected() {
            assertThatThrownBy(() -> new Poblacion(new PostalCode("15165"), null, "prov", new Pais("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null provincia throws NullPointerException")
        void nullProvincia_rejected() {
            assertThatThrownBy(() -> new Poblacion(new PostalCode("15165"), "city", null, new Pais("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null pais throws NullPointerException")
        void nullPais_rejected() {
            assertThatThrownBy(() -> new Poblacion(new PostalCode("15165"), "city", "prov", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
