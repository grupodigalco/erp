package com.digalco.erp.shared.infrastructure.erp.mapping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MappingUtils (truncate + nz primitives used across every mapper)")
class MappingUtilsTest {

    // ====================================================================
    // truncate(value, max) — substring-or-verbatim helper
    //
    // Comportamiento:
    //   - null          → null (sin NPE, sin coerción a "")
    //   - |v| ≤ max     → verbatim
    //   - |v|  > max    → substring(0, max)  (NO null-pad, NO elision)
    //   - max == 0      → substring(0, 0) == "" para cualquier v no-null
    // Se usa en derived fields (email/percon/nomcom/libre1) que silenciosamente
    // colapsan al cap del DDL varchar de Wingest. Round-trip fields (cif/iban)
    // NO pasan por aquí — esos viven en el use case y se devuelven como 422.
    // ====================================================================

    @Nested
    @DisplayName("truncate(value, max)")
    class Truncate {

        @Test
        @DisplayName("null value → null (no coerción a string vacío, sin NPE)")
        void truncate_null_value_returns_null() {
            assertThat(MappingUtils.truncate(null, 10))
                    .as("null input must pass through verbatim, NEVER collapse to '' (silent coercion hides bugs)")
                    .isNull();
        }

        @Test
        @DisplayName("value más corto que max → verbatim (sin padding, sin recortes)")
        void truncate_value_shorter_than_max_returns_verbatim() {
            assertThat(MappingUtils.truncate("abc", 10))
                    .as("short values must pass through untouched — the helper is conservative")
                    .isEqualTo("abc");
        }

        @Test
        @DisplayName("value de exactamente max chars → verbatim (boundary, no off-by-one)")
        void truncate_value_exactly_max_chars_returns_verbatim() {
            String ten = "abcdefghij";
            assertThat(MappingUtils.truncate(ten, 10))
                    .as("boundary: |value| == max must NOT be truncated (substring(0,max) is exclusive)")
                    .isEqualTo(ten)
                    .hasSize(10);
        }

        @Test
        @DisplayName("value más largo que max → substring(0, max) (recorte al inicio, sin elision final)")
        void truncate_value_longer_than_max_returns_substring_0_max() {
            String eleven = "abcdefghijk";
            assertThat(MappingUtils.truncate(eleven, 10))
                    .as("overflow: substring(0, max) keeps the leading max chars, drops the tail")
                    .isEqualTo("abcdefghij")
                    .hasSize(10)
                    .doesNotContain("k");
        }

        @Test
        @DisplayName("max == 0 → substring(0, 0) == \"\" para cualquier value no-null")
        void truncate_zero_max_returns_empty_string() {
            assertThat(MappingUtils.truncate("abc", 0))
                    .as("max=0 collapses any non-null value to '' — but null still returns null")
                    .isEmpty();
        }

        @Test
        @DisplayName("max == 0 con value null → null (la rama null manda sobre la del substring)")
        void truncate_zero_max_with_null_returns_null() {
            assertThat(MappingUtils.truncate(null, 0))
                    .as("null short-circuits before the length check; max=0 with null is null, not ''")
                    .isNull();
        }
    }

    // ====================================================================
    // nz(value) — null-to-empty collapse
    //
    // Comportamiento: null → "" (todo lo demás verbatim, sin trim).
    // Se usa para campos nullable del DDL (tel1/email/percon en blanco)
    // antes de aplicar el bypass canónico del VO.
    // ====================================================================

    @Nested
    @DisplayName("nz(value)")
    class Nz {

        @Test
        @DisplayName("null → \"\" (colapso a string vacío, sin NPE)")
        void nz_null_returns_empty_string() {
            assertThat(MappingUtils.nz(null))
                    .as("null must collapse to '' so the downstream VO bypass canonical stays safe")
                    .isEmpty();
        }

        @Test
        @DisplayName("\"\" → \"\" (verbatim — el helper NO trimea, NO normaliza blanks)")
        void nz_empty_string_returns_empty_string() {
            assertThat(MappingUtils.nz(""))
                    .as("empty input is already a present-but-empty string — pass through verbatim")
                    .isEmpty();
        }

        @Test
        @DisplayName("\"x\" → \"x\" (verbatim — el helper no es un trim, no toca contenido)")
        void nz_non_blank_returns_verbatim() {
            assertThat(MappingUtils.nz("x"))
                    .as("non-null input must pass through verbatim; nz is a null-collapse, not a trim")
                    .isEqualTo("x");
        }

        @Test
        @DisplayName("\"   \" (whitespace) → \"   \" verbatim — nz no colapsa blanks a \"\"")
        void nz_whitespace_only_returns_verbatim() {
            assertThat(MappingUtils.nz("   "))
                    .as("whitespace is a non-null string — nz must NOT collapse it to empty (blank-cell is the caller's responsibility)")
                    .isEqualTo("   ");
        }
    }

    // ====================================================================
    // nullIfBlank(value) — blank-to-null collapse
    //
    // Comportamiento: null/blank → null (todo lo demás verbatim, sin trim).
    // Es el helper de "ausencia" del read path: un valor ausente en el ERP
    // se proyecta como null, nunca como un VO vacío.
    // ====================================================================

    @Nested
    @DisplayName("nullIfBlank(value)")
    class NullIfBlank {

        @Test
        @DisplayName("null → null (ausencia, sin coerción a \"\")")
        void nullIfBlank_null_returns_null() {
            assertThat(MappingUtils.nullIfBlank(null))
                    .as("null input must pass through as null — absence is null, never ''")
                    .isNull();
        }

        @Test
        @DisplayName("\"\" → null (la cadena vacía es ausencia)")
        void nullIfBlank_empty_string_returns_null() {
            assertThat(MappingUtils.nullIfBlank(""))
                    .as("an empty string is an absent value — it must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("\"   \" (whitespace) → null (el blank también es ausencia)")
        void nullIfBlank_whitespace_only_returns_null() {
            assertThat(MappingUtils.nullIfBlank("   "))
                    .as("a blank string is an absent value — it must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("\"value\" → \"value\" (verbatim — el helper no es un trim)")
        void nullIfBlank_non_blank_returns_verbatim() {
            assertThat(MappingUtils.nullIfBlank("value"))
                    .as("a present value must pass through verbatim")
                    .isEqualTo("value");
        }
    }

    // ====================================================================
    // valueObjectOrNull(rawValue, factory) — ausencia → null, valor → VO
    //
    // Comportamiento:
    //   - null/blank → null (ausencia) y la factory NO se invoca
    //   - presente   → la factory validada del VO aplicada al valor
    // La factory nunca recibe null: create(null) lanza InvalidNameException
    // en los VOs de nombre, así que la ausencia debe resolverse antes.
    // ====================================================================

    @Nested
    @DisplayName("valueObjectOrNull(rawValue, factory)")
    class ValueObjectOrNull {

        @Test
        @DisplayName("null → null (ausencia, sin invocar la factory)")
        void valueObjectOrNull_null_returns_null_without_invoking_factory() {
            boolean[] factoryInvoked = {false};

            String result = MappingUtils.valueObjectOrNull(null, value -> {
                factoryInvoked[0] = true;
                return value;
            });

            assertThat(result).isNull();
            assertThat(factoryInvoked[0])
                    .as("the factory must NOT be invoked for an absent value — create(null) would throw")
                    .isFalse();
        }

        @Test
        @DisplayName("\"   \" (whitespace) → null (el blank es ausencia, sin invocar la factory)")
        void valueObjectOrNull_blank_returns_null_without_invoking_factory() {
            boolean[] factoryInvoked = {false};

            String result = MappingUtils.valueObjectOrNull("   ", value -> {
                factoryInvoked[0] = true;
                return value;
            });

            assertThat(result).isNull();
            assertThat(factoryInvoked[0])
                    .as("a blank value must NOT reach the factory")
                    .isFalse();
        }

        @Test
        @DisplayName("\"value\" → el VO construido por la factory validada")
        void valueObjectOrNull_present_value_delegates_to_factory() {
            String result = MappingUtils.valueObjectOrNull("value", String::toUpperCase);

            assertThat(result)
                    .as("a present value must be delegated to the VO's validated factory")
                    .isEqualTo("VALUE");
        }
    }
}