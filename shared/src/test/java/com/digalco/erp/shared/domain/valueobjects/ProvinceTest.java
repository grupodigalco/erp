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
 * Invariants pinned by {@link Province}:
 * <ul>
 *   <li>{@code Province.create(value)} rejects {@code null} or blank with
 *       {@link InvalidNameException}.</li>
 *   <li>The canonical constructor is a passthrough: it does NOT trim,
 *       does NOT validate. Legacy rows that pre-date the non-blank rule
 *       must still load; this seam is what makes that possible. See ADR-007.</li>
 * </ul>
 */
@DisplayName("Province value object")
class ProvinceTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("non-blank province is accepted and stored verbatim")
        void create_accepted() {
            Province p = Province.create("A Coruña");
            assertThat(p.value()).isEqualTo("A Coruña");
        }

        @Test
        @DisplayName("province accepts Spain's accented province names (e.g. Madrid, Barcelona, València)")
        void create_acceptsAccentedNames() {
            Province p = Province.create("València");
            assertThat(p.value()).isEqualTo("València");
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("null value throws InvalidNameException with fieldName=\"province\"")
        void nullValue_throws() {
            assertThatThrownBy(() -> Province.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .hasFieldOrPropertyWithValue("fieldName", "province");
        }

        @ParameterizedTest(name = "blank value \"{0}\" throws InvalidNameException")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        void blankValue_throws(String candidate) {
            assertThatThrownBy(() -> Province.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .hasFieldOrPropertyWithValue("fieldName", "province");
        }
    }

    @Nested
    @DisplayName("bypass construction (new Province(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Province(null) succeeds — null is preserved for Entity → Domain legacy rows")
        void bypass_nullPreserved() {
            Province p = new Province(null);
            assertThat(p.value()).isNull();
        }

        @Test
        @DisplayName("new Province(\"\") succeeds — blank is preserved for legacy rows")
        void bypass_blankPreserved() {
            Province p = new Province("");
            assertThat(p.value()).isEqualTo("");
        }

        @Test
        @DisplayName("new Province(value) preserves the value verbatim (no trim, no case folding)")
        void bypass_verbatim() {
            Province p = new Province("  a coruña  ");
            assertThat(p.value()).isEqualTo("  a coruña  ");
        }

        @Test
        @DisplayName("two Province instances with same value are equal (record semantics)")
        void equality() {
            Province a = new Province("Madrid");
            Province b = new Province("Madrid");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}