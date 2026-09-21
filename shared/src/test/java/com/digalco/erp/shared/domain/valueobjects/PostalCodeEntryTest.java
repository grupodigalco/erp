package com.digalco.erp.shared.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariants pinned by {@link PostalCodeEntry} (design &sect;4.4 / &sect;4.5): the four
 * components must all be non-null. No additional invariant &mdash; {@link PostalCodeEntry}
 * is a read-only projection, not an aggregate root.
 */
@DisplayName("PostalCodeEntry value object")
class PostalCodeEntryTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("round-trips a fully-populated projection")
        void roundTrip() {
            PostalCode postalCode = new PostalCode("15165");
            Country country = new Country("ESP");
            PostalCodeEntry p = new PostalCodeEntry(postalCode, "A Coruña", "A Coruña", country);

            assertThat(p.postalCode()).isEqualTo(postalCode);
            assertThat(p.city()).isEqualTo("A Coruña");
            assertThat(p.province()).isEqualTo("A Coruña");
            assertThat(p.country()).isEqualTo(country);
        }

        @Test
        @DisplayName("record equality holds across identical inputs")
        void equality_byValue() {
            PostalCodeEntry a = new PostalCodeEntry(new PostalCode("15165"), "A Coruña", "A Coruña", new Country("ESP"));
            PostalCodeEntry b = new PostalCodeEntry(new PostalCode("15165"), "A Coruña", "A Coruña", new Country("ESP"));

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("postal code and country are auto-normalised by their VOs (trim + upper-case)")
        void components_autoNormalised() {
            PostalCodeEntry p = new PostalCodeEntry(new PostalCode("  15165  "), "A Coruña", "A Coruña", new Country("esp"));

            assertThat(p.postalCode().value()).isEqualTo("15165");
            assertThat(p.country().code()).isEqualTo("ESP");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null postalCode throws NullPointerException")
        void nullPostalCode_rejected() {
            assertThatThrownBy(() -> new PostalCodeEntry(null, "city", "prov", new Country("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null city throws NullPointerException")
        void nullCity_rejected() {
            assertThatThrownBy(() -> new PostalCodeEntry(new PostalCode("15165"), null, "prov", new Country("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null province throws NullPointerException")
        void nullProvince_rejected() {
            assertThatThrownBy(() -> new PostalCodeEntry(new PostalCode("15165"), "city", null, new Country("ESP")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("null country throws NullPointerException")
        void nullCountry_rejected() {
            assertThatThrownBy(() -> new PostalCodeEntry(new PostalCode("15165"), "city", "prov", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
