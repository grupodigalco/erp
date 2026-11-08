package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderUsupropFormatter (4-line composition for the usuprop column)")
class ProviderUsupropFormatterTest {

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    @Nested
    @DisplayName("format: 4 lines joined with '\\n'")
    class Format {

        @Test
        @DisplayName("With projection: 4 complete lines — legalName, cal1, 'postalCode city', 'province (country)'")
        void format_with_projection_joins_4_lines_with_newline() {
            String usuprop = ProviderUsupropFormatter.format(
                    "Acme Proveedor S.L.",
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("usuprop is 4 lines joined with '\\n'; line4 uses the projection's province + country")
                    .isEqualTo("Acme Proveedor S.L.\nCL Real 6\n15010 A Coruña\nA Coruña (España)");
            assertThat(usuprop)
                    .as("with a populated line 4, the usuprop string does NOT end with a newline")
                    .doesNotEndWith("\n");
        }

        @Test
        @DisplayName("Without projection: line4 collapses to '' (the only branch that flips on projection presence)")
        void format_without_projection_collapses_line4_to_empty() {
            String usuprop = ProviderUsupropFormatter.format(
                    "Acme Proveedor S.L.",
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    null);

            assertThat(usuprop)
                    .as("without projection: line3 keeps postalCode + city from the address; line4 collapses to ''")
                    .isEqualTo("Acme Proveedor S.L.\nCL Real 6\n15010 A Coruña\n");
            assertThat(usuprop)
                    .as("a collapsed line 4 leaves a trailing '\\n' as the separator of an empty 4th line")
                    .endsWith("\n");
        }

        @Test
        @DisplayName("Null legalName renders as empty string via MappingUtils.nz (no NPE, no 'null' literal)")
        void format_null_legal_name_renders_as_empty_string_via_nz() {
            String usuprop = ProviderUsupropFormatter.format(
                    null,
                    "CL Real 6",
                    "15010",
                    "A Coruña",
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("null legalName → line 1 is '' (via nz); the remaining 3 lines stay populated")
                    .isEqualTo("\nCL Real 6\n15010 A Coruña\nA Coruña (España)");
            assertThat(usuprop)
                    .as("the 'null' literal must NEVER appear in the usuprop string — nz() collapses before any string concat")
                    .doesNotContain("null");
        }

        @Test
        @DisplayName("Null call1 collapses via nz (no 'null' literal anywhere in the joined string)")
        void format_null_call1_collapses_via_nz() {
            String usuprop = ProviderUsupropFormatter.format(
                    "Acme Proveedor S.L.",
                    null,
                    "15010",
                    "A Coruña",
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("null call1 → line 2 is '' (via nz); the other lines stay populated")
                    .isEqualTo("Acme Proveedor S.L.\n\n15010 A Coruña\nA Coruña (España)")
                    .doesNotContain("null");
        }

@Test
        @DisplayName("Null call1 collapses via nz (line 2 is empty); null projection collapses line 4")
        void format_null_call1_and_null_projection_collapse_via_nz() {
            String usuprop = ProviderUsupropFormatter.format(
                    "Acme Proveedor S.L.",
                    null,
                    "15010",
                    "A Coruña",
                    null);

            assertThat(usuprop)
                    .as("null call1 collapses via nz to '' (line 2); postalCode+city still join; projection==null collapses line 4")
                    .isEqualTo("Acme Proveedor S.L.\n\n15010 A Coruña\n");
        }

        @Test
        @DisplayName("The canonical DE provider produces the 4-line usuprop of the seeded row")
        void format_canonical_provider_produces_the_seeded_usuprop() {
            String usuprop = ProviderUsupropFormatter.format(
                    Provider3366.LEGAL_NAME,
                    Provider3366.STREET,
                    Provider3366.POSTAL_CODE,
                    Provider3366.CITY,
                    Provider3366.POPULATION);

            assertThat(usuprop)
                    .as("the seeded row stores the legal name, the street, 'postalCode city' and 'province (country)'")
                    .isEqualTo(Provider3366.USUPROP);
        }

        @Test
        @DisplayName("Null postalCode + null city → ' ' (single space, via nz per part) — never emits the literal 'null'")
        void format_null_postalCode_and_null_city_collapse_via_nz_per_part() {
            String usuprop = ProviderUsupropFormatter.format(
                    "Acme Proveedor S.L.",
                    "CL Real 6",
                    null,
                    null,
                    SPANISH_PROJECTION);

            assertThat(usuprop)
                    .as("line 3 must null-collapse per part (never emit the literal 'null null')")
                    .doesNotContain("null")
                    .isEqualTo("Acme Proveedor S.L.\nCL Real 6\n \nA Coruña (España)");
        }
    }
}