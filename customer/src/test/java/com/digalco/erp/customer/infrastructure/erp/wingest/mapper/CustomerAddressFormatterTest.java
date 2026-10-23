package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerAddressFormatter.formatStreet (5-field Spanish-style street composition with 100-char cap)")
class CustomerAddressFormatterTest {

    private static final int MAX_LEN = 100;

    // ====================================================================
    // formatStreet(type, name, number, floor, apartment)
    //
    // Reglas de composición (cal1 es varchar(100) en Wingest):
    //   type + name        → " "  (un solo espacio, sin coma)
    //   + number           → ", " (coma + espacio — el número es siempre "trailing")
    //   + floor            → ", " (separador estándar)
    //   + apartment        → " "  (cuando floor = sin PISO, ", " antes)
    //                        " "  (cuando floor + apartment, espacio — NO HECHO)
    // Cada campo ausente (null O blank) se salta — no se imprimen separadores
    // huérfanos. El resultado se trunca silenciosamente a 100 chars.
    // ====================================================================

    @Nested
    @DisplayName("field composition (separator rules)")
    class Composition {

        @Test
        @DisplayName("Los cinco campos juntos producen 'type name, number, floor apartment' sin separador colgante")
        void formatStreet_all_five_fields_join_with_proper_separators() {
            String result = CustomerAddressFormatter.formatStreet("CL", "Real", "6", "1º", "A");

            assertThat(result)
                    .as("the canonical 5-field composition: type+' '+name+', '+number+', '+floor+' '+apartment")
                    .isEqualTo("CL Real, 6, 1º A")
                    .doesNotEndWith(",")
                    .doesNotEndWith(" ")
                    .hasSize("CL Real, 6, 1º A".length());
        }

        @Test
        @DisplayName("Sólo type + name → 'type name' (un solo espacio, sin coma)")
        void formatStreet_only_type_and_name_joins_with_space() {
            String result = CustomerAddressFormatter.formatStreet("CL", "Real", null, null, null);

            assertThat(result)
                    .as("type+name uses a single space — the comma+space only appears before a trailing number/floor")
                    .isEqualTo("CL Real")
                    .doesNotContain(",");
        }

        @Test
        @DisplayName("type + name + number → 'type name, number' (el número se une con ', ')")
        void formatStreet_only_number_joins_with_comma_space() {
            String result = CustomerAddressFormatter.formatStreet("CL", "Real", "6", null, null);

            assertThat(result)
                    .as("number is always a trailing field — joined with ', ' once there is preceding content")
                    .isEqualTo("CL Real, 6")
                    .contains(", 6");
        }

        @Test
        @DisplayName("type + name + floor → 'type name, floor' (sin apartment, floor se une con ', ')")
        void formatStreet_only_floor_joins_with_comma_space() {
            String result = CustomerAddressFormatter.formatStreet("CL", "Real", null, "1º", null);

            assertThat(result)
                    .as("floor without apartment joins the preceding content with ', '")
                    .isEqualTo("CL Real, 1º")
                    .contains(", 1º");
        }

        @Test
        @DisplayName("type + name + apartment (sin floor) → 'type name, apartment' (rama else-if del bloque floor)")
        void formatStreet_only_apartment_without_floor_joins_with_comma_space() {
            String result = CustomerAddressFormatter.formatStreet("CL", "Real", null, null, "A");

            assertThat(result)
                    .as("apartment without floor takes the else-if branch — joined with ', ' to preceding content")
                    .isEqualTo("CL Real, A")
                    .contains(", A");
        }

        @Test
        @DisplayName("Sólo floor + apartment (sin contenido previo) → 'floor apartment' (espacio, sin coma inicial)")
        void formatStreet_floor_and_apartment_joined_with_space_no_comma() {
            String result = CustomerAddressFormatter.formatStreet(null, null, null, "1º", "A");

            assertThat(result)
                    .as("floor+apartment alone: no leading comma (sb starts empty), joined internally with a single space")
                    .isEqualTo("1º A")
                    .hasSize(4)
                    .doesNotStartWith(",")
                    .doesNotStartWith(" ");
        }
    }

    // ====================================================================
    // isPresent guard — null y blank son equivalentes (ambos se saltan)
    // ====================================================================

    @Nested
    @DisplayName("null / blank fields are skipped (no orphan delimiters)")
    class SkippedFields {

        @Test
        @DisplayName("type y number en blanco (whitespace) se omiten — sólo emite 'Real, A'")
        void formatStreet_null_or_blank_fields_are_skipped() {
            String result = CustomerAddressFormatter.formatStreet("   ", "Real", "", " ", "A");

            assertThat(result)
                    .as("blank and whitespace-only fields are equivalent to absent — no leading/trailing separators")
                    .isEqualTo("Real, A")
                    .startsWith("Real")
                    .endsWith("A");
        }

        @Test
        @DisplayName("Todos los campos null/blank → string vacío (sin separadores huérfanos)")
        void formatStreet_all_blank_returns_empty_string() {
            String result = CustomerAddressFormatter.formatStreet(null, null, null, null, null);

            assertThat(result)
                    .as("all fields absent → empty string — never ', ' or '  ' (no orphan delimiters)")
                    .isEmpty();
        }

        @Test
        @DisplayName("Todos los campos blank (whitespace) → string vacío (isPresent rechaza blank)")
        void formatStreet_all_whitespace_returns_empty_string() {
            String result = CustomerAddressFormatter.formatStreet("", "  ", "\t", "\n", "  ");

            assertThat(result)
                    .as("whitespace-only fields are treated as absent — isPresent rejects blanks")
                    .isEmpty();
        }
    }

    // ====================================================================
    // Cap de 100 chars — varchar(100) en DDL cal1
    // ====================================================================

    @Nested
    @DisplayName("result truncation at 100 chars (cal1 varchar(100) cap)")
    class Truncation {

        @Test
        @DisplayName("Resultado de exactamente 100 chars → verbatim (no se trunca)")
        void formatStreet_result_at_100_chars_is_not_truncated() {
            // 3 'a' + " " + 6 'b' = 10 chars — rellenamos con un único más para llegar a 100.
            String type = "a";                  // 1
            String name = "b".repeat(98);       // 98
            String composed = type + " " + name; // 100 chars

            assertThat(composed).hasSize(100);
            assertThat(CustomerAddressFormatter.formatStreet(type, name, null, null, null))
                    .as("exactly 100 chars passes through verbatim — boundary, not over")
                    .isEqualTo(composed)
                    .hasSize(100);
        }

        @Test
        @DisplayName("Resultado de 101 chars → truncado a substring(0, 100)")
        void formatStreet_result_exceeding_100_chars_is_truncated() {
            // 101 chars total: type + " " + name.
            String type = "a";                  // 1
            String name = "b".repeat(99);       // 99 → total 101
            String composed = type + " " + name;
            assertThat(composed).hasSize(101);

            assertThat(CustomerAddressFormatter.formatStreet(type, name, null, null, null))
                    .as(">100 chars: substring(0, 100) keeps the leading cap, drops the tail (no '...' marker)")
                    .hasSize(MAX_LEN)
                    .isEqualTo(composed.substring(0, MAX_LEN));
        }

        @Test
        @DisplayName("Cinco campos cuyo concatenado excede 100 → resultado final truncado a 100")
        void formatStreet_five_long_fields_truncated_at_cap() {
            // 30 chars cada uno (incluye separadores: 1 + 1 + 2 + 2 + 1 = 7 separadores, 25 chars de payload).
            // 30 + 30 + 30 + 30 + 30 = 150 chars, claramente sobre el cap.
            String field30 = "X".repeat(30);

            assertThat(CustomerAddressFormatter.formatStreet(field30, field30, field30, field30, field30))
                    .as("five long fields overflow: the formatter caps the final string at varchar(100)")
                    .hasSize(MAX_LEN);
        }
    }
}