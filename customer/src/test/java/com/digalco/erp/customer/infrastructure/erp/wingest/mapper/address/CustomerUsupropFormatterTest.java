package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerUsupropFormatter (4-line composition for the usuprop column)")
class CustomerUsupropFormatterTest {

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    // ====================================================================
    // format — 4-line composition joined with '\n'
    //
    // line 1: legalName (via MappingUtils.nz → null collapses to "")
    // line 2: cal1      (via MappingUtils.nz)
    // line 3: postalCode + " " + city
    // line 4: projection.province() + " (" + projection.country() + ")"
    //         (when projection != null) — else collapses to ""
    // ====================================================================

    @Nested
    @DisplayName("format: 4 lines joined with '\\n'")
    class Format {

        @Test
        @DisplayName("With projection: 4 complete lines — legalName, cal1, 'postalCode city', 'province (country)'")
        void format_with_projection_joins_4_lines_with_newline() {
            String usuprop = CustomerUsupropFormatter.format(
                    "Acme S.L.",
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("usuprop is 4 lines joined with '\\n'; line4 uses the projection's province + country")
                    .isEqualTo("Acme S.L.\nCL Real 6\n15010 A Coruña\nA Coruña (España)");
            // Trailing newline separator antes de la línea 4 — la composición
            // SIEMPRE termina con un '\n' entre cada par de líneas, incluyendo
            // la última (vacía o no). Aquí la línea 4 no es vacía, así que el
            // string termina con ')' (no con '\n').
            assertThat(usuprop)
                    .as("with a populated line 4, the usuprop string does NOT end with a newline")
                    .doesNotEndWith("\n");
        }

        @Test
        @DisplayName("Without projection: line4 collapses to '' (the only branch that flips on projection presence)")
        void format_without_projection_collapses_line4_to_empty() {
            // Spec note: la rama `projection == null` SOLO vacía line4.
            // line3 sigue siendo `address.postalCode() + " " + address.city()`
            // porque la fuente de la línea 3 es SIEMPRE la dirección
            // (per Q4: "el city que escribió Datom"), no la proyección.
            String usuprop = CustomerUsupropFormatter.format(
                    "Acme S.L.",
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    null);

            assertThat(usuprop)
                    .as("without projection: line3 keeps postalCode + city from the address; line4 collapses to ''")
                    .isEqualTo("Acme S.L.\nCL Real 6\n15010 A Coruña\n");
            // El '\n' final antes del vacío es la firma del "colapsa line4".
            assertThat(usuprop)
                    .as("a collapsed line 4 leaves a trailing '\\n' as the separator of an empty 4th line")
                    .endsWith("\n");
        }

        @Test
        @DisplayName("Null legalName renders as empty string via MappingUtils.nz (no NPE, no 'null' literal)")
        void format_null_legal_name_renders_as_empty_string_via_nz() {
            String usuprop = CustomerUsupropFormatter.format(
                    null,
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    SPANISH_PROJECTION);

            // La línea 1 es "" (no la cadena "null"), demostrando que MappingUtils.nz
            // colapsó null → "". El resto sigue intacto.
            assertThat(usuprop)
                    .as("null legalName → line 1 is '' (via nz); the remaining 3 lines stay populated")
                    .isEqualTo("\nCL Real 6\n15010 A Coruña\nA Coruña (España)");
            assertThat(usuprop)
                    .as("the 'null' literal must NEVER appear in the usuprop string — nz() collapses before any string concat")
                    .doesNotContain("null");
        }

        @Test
        @DisplayName("Null postalCode + null city → ' ' (single space, via nz per part) — never emits the literal 'null'")
        void format_null_postalCode_and_null_city_collapse_via_nz_per_part() {
            String usuprop = CustomerUsupropFormatter.format(
                    "Acme S.L.",
                    "CL Real 6",
                    null,
                    null,
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("line 3 must null-collapse per part (never emit the literal 'null null')")
                    .doesNotContain("null")
                    .isEqualTo("Acme S.L.\nCL Real 6\n \nA Coruña (España)");
        }
    }
}