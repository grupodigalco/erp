package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TipcliColumnResolver (customerType + identification → tipcli)")
class TipcliColumnResolverTest {

    private static final String TIPCLI_COL = "COL";
    private static final String TIPCLI_ORG = "ORG";
    private static final String TIPCLI_EMPP = "EMPP";
    private static final String TIPCLI_PAR = "PAR";
    private static final String TIPCLI_DIS = "DIS";
    private static final String TIPCLI_DIS2 = "DIS2";

    // --------------------------------------------------------------------
    // Branch: customerType = "Distribución" (DIS / DIS2)
    // Se evalúa ANTES que las actividades — si aplica, las actividades no
    // importan. DIS2 requiere régimen R1 o R2 Y taxInvestment = true.
    // --------------------------------------------------------------------

    @Test
    @DisplayName("Distribución + R1 + taxInvestment → 'DIS2'")
    void customerType_Distribucion_with_R1_and_taxInvestment_projects_to_DIS2() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Distribución"),
                identification(VatRegime.of("R1"), true));

        assertThat(tipcli).isEqualTo(TIPCLI_DIS2);
    }

    @Test
    @DisplayName("Distribución + R2 + taxInvestment → 'DIS2'")
    void customerType_Distribucion_with_R2_and_taxInvestment_projects_to_DIS2() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Distribución"),
                identification(VatRegime.of("R2"), true));

        assertThat(tipcli).isEqualTo(TIPCLI_DIS2);
    }

    @Test
    @DisplayName("Distribución + R1 sin taxInvestment → 'DIS' (no DIS2)")
    void customerType_Distribucion_with_R1_no_investment_projects_to_DIS() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Distribución"),
                identification(VatRegime.of("R1"), false));

        assertThat(tipcli)
                .as("Without taxInvestment, even R1 must collapse to plain 'DIS' — DIS2 is the investment flag")
                .isEqualTo(TIPCLI_DIS);
    }

    @Test
    @DisplayName("Distribución + R3 + taxInvestment → 'DIS' (R3 está fuera del rango R1/R2)")
    void customerType_Distribucion_with_R3_falls_back_to_DIS() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Distribución"),
                identification(VatRegime.of("R3"), true));

        assertThat(tipcli)
                .as("Only R1 or R2 unlock DIS2 — any other regime (R3, R4, …) stays at DIS even with taxInvestment")
                .isEqualTo(TIPCLI_DIS);
    }

    @Test
    @DisplayName("Distribución se evalúa antes que las actividades: si aplica, las actividades no importan")
    void customerType_Distribucion_overrides_activity_precedence() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Distribución"),
                identification(VatRegime.of("R1"), false, List.of("COL", "ORG", "EMPP")));

        assertThat(tipcli)
                .as("The Distribución branch fires before activity precedence — COL/ORG/EMPP do NOT override DIS")
                .isEqualTo(TIPCLI_DIS);
    }

    // --------------------------------------------------------------------
    // Branch: vatRegime = R2 (sin Distribución) → EMPP
    // R2 sobrescribe la precedencia de actividades: gana sobre COL/ORG.
    // --------------------------------------------------------------------

    @Test
    @DisplayName("R2 + cualquier actividad → 'EMPP' (precedencia sobre actividades)")
    void vatRegime_R2_overrides_activity_precedence_with_EMPP() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R2"), false, List.of("COL", "ORG")));

        assertThat(tipcli)
                .as("R2 must win over COL/ORG — Distribución branch didn't apply, so R2 is the next gate")
                .isEqualTo(TIPCLI_EMPP);
    }

    // --------------------------------------------------------------------
    // Branch: precedencia de actividades COL > ORG > EMPP > PAR
    // El orden de inserción en el Set NO afecta al resultado.
    // --------------------------------------------------------------------

    @Test
    @DisplayName("COL gana sobre EMPP y Particulares")
    void activity_COL_overrides_EMPP_and_Particulares() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("COL", "EMPP", "Particulares")));

        assertThat(tipcli).isEqualTo(TIPCLI_COL);
    }

    @Test
    @DisplayName("COL gana sobre ORG y EMPP")
    void activity_COL_overrides_ORG_and_EMPP() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("COL", "ORG", "EMPP")));

        assertThat(tipcli).isEqualTo(TIPCLI_COL);
    }

    @Test
    @DisplayName("COL gana sobre ORG y Particulares")
    void activity_COL_overrides_ORG_and_Particulares() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("ORG", "COL", "Particulares")));

        assertThat(tipcli).isEqualTo(TIPCLI_COL);
    }

    @Test
    @DisplayName("ORG gana sobre EMPP y Particulares")
    void activity_ORG_overrides_EMPP_and_Particulares() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("ORG", "EMPP", "Particulares")));

        assertThat(tipcli).isEqualTo(TIPCLI_ORG);
    }

    @Test
    @DisplayName("EMPP cuando solo queda él (sin COL, ORG, Particulares)")
    void activity_EMPP_alone_projects_to_EMPP() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("EMPP")));

        assertThat(tipcli).isEqualTo(TIPCLI_EMPP);
    }

    @Test
    @DisplayName("Particulares → 'PAR' (sin COL, ORG, EMPP)")
    void activity_Particulares_projects_to_PAR() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("Particulares")));

        assertThat(tipcli).isEqualTo(TIPCLI_PAR);
    }

    @Test
    @DisplayName("Actividad no reconocida → 'PAR' (default fallback)")
    void activity_unknown_value_falls_back_to_PAR() {
        String tipcli = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("Distribuidor")));

        assertThat(tipcli)
                .as("Unknown activity names must collapse to the 'PAR' default — never silently mapped to EMPP")
                .isEqualTo(TIPCLI_PAR);
    }

    @Test
    @DisplayName("COL en cualquier posición del Set: la precedencia no depende del orden de inserción")
    void activity_COL_wins_regardless_of_insertion_order() {
        String firstPos = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("COL", "EMPP")));
        String lastPos = TipcliColumnResolver.resolve(
                customerType("Cualquier otro valor"),
                identification(VatRegime.of("R1"), false, List.of("EMPP", "COL")));

        assertThat(firstPos).isEqualTo(TIPCLI_COL);
        assertThat(lastPos).isEqualTo(TIPCLI_COL);
    }

    // --------------------------------------------------------------------
    // Read path: tipcli → Activity (mirror of resolve(customerType, identification)).
    // Mapeo simétrico con el write path: COL/ORG/EMPP → mismo código,
    // PAR → "Particulares" (etiqueta canónica de dominio),
    // DIS/DIS2 → "Distribución" (etiqueta de CustomerTypeName que originó la rama),
    // fallback → "Particulares" (espejo del default return "PAR" del write path).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("resolveActivity (read path — tipcli → Activity)")
    class ResolveActivity {

        @Test
        @DisplayName("tipcli 'COL' → Activity con único 'COL'")
        void tipcli_COL_projects_to_Activity_COL() {
            assertThat(TipcliColumnResolver.resolveActivity("COL").values())
                    .containsExactly("COL");
        }

        @Test
        @DisplayName("tipcli 'ORG' → Activity con único 'ORG'")
        void tipcli_ORG_projects_to_Activity_ORG() {
            assertThat(TipcliColumnResolver.resolveActivity("ORG").values())
                    .containsExactly("ORG");
        }

        @Test
        @DisplayName("tipcli 'EMPP' → Activity con único 'EMPP'")
        void tipcli_EMPP_projects_to_Activity_EMPP() {
            assertThat(TipcliColumnResolver.resolveActivity("EMPP").values())
                    .containsExactly("EMPP");
        }

        @Test
        @DisplayName("tipcli 'PAR' → Activity con 'Particulares' (etiqueta canónica de dominio)")
        void tipcli_PAR_projects_to_Activity_Particulares() {
            assertThat(TipcliColumnResolver.resolveActivity("PAR").values())
                    .as("'PAR' is the Wingest code for Particulares — the write path resolves Activity('Particulares') → 'PAR'")
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("tipcli 'DIS' → Activity con 'Distribución' (origen: CustomerTypeName)")
        void tipcli_DIS_projects_to_Activity_Distribucion() {
            assertThat(TipcliColumnResolver.resolveActivity("DIS").values())
                    .as("'DIS' originates from CustomerTypeName='Distribución' branch on the write path")
                    .containsExactly("Distribución");
        }

        @Test
        @DisplayName("tipcli 'DIS2' → Activity con 'Distribución' (DIS2 = DIS + inversión)")
        void tipcli_DIS2_projects_to_Activity_Distribucion() {
            assertThat(TipcliColumnResolver.resolveActivity("DIS2").values())
                    .as("'DIS2' is a 'DIS' with taxInvestment flag — still Distribución at the domain layer")
                    .containsExactly("Distribución");
        }

        @Test
        @DisplayName("tipcli en minúsculas + espacios → normaliza y resuelve (tolerante a DDL char(N))")
        void tipcli_lowercase_with_padding_normalizes_and_resolves() {
            assertThat(TipcliColumnResolver.resolveActivity(" col ").values())
                    .as("DDL char(N) padding is tolerated — ' col ' / 'COL' / ' col' are equivalent")
                    .containsExactly("COL");
        }

        @Test
        @DisplayName("tipcli ' par ' (case-fold + trim) → Activity con 'Particulares'")
        void tipcli_PAR_lowercase_padded_normalizes_and_resolves() {
            assertThat(TipcliColumnResolver.resolveActivity(" par ").values())
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("tipcli vacío (DDL NOT NULL default '') → fallback 'Particulares' (defensivo, no NPE)")
        void tipcli_empty_falls_back_to_Particulares() {
            assertThat(TipcliColumnResolver.resolveActivity("").values())
                    .as("Empty tipcli must NOT throw — collapses to the symmetric fallback matching the write-path default 'PAR'")
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("tipcli null (defensivo) → fallback 'Particulares' (no NPE)")
        void tipcli_null_falls_back_to_Particulares() {
            assertThat(TipcliColumnResolver.resolveActivity(null).values())
                    .as("Null tipcli must NOT throw NPE — symmetric fallback mirrors write-path default")
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("tipcli desconocido (e.g. 'XXX') → fallback 'Particulares' (OCP-friendly)")
        void tipcli_unknown_value_falls_back_to_Particulares() {
            assertThat(TipcliColumnResolver.resolveActivity("XXX").values())
                    .as("Unrecognized tipcli codes must collapse to a coherent default — never silently mapped to EMPP or COL")
                    .containsExactly("Particulares");
        }
    }

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static CustomerTypeName customerType(String value) {
        return new CustomerTypeName(value);
    }

    private static CustomerIdentification identification(VatRegime regime, boolean taxInvestment) {
        return identification(regime, taxInvestment, List.of("EMPP"));
    }

    private static CustomerIdentification identification(VatRegime regime,
                                                        boolean taxInvestment,
                                                        List<String> activities) {
        Country es = Country.create("ES", "España");
        return CustomerIdentification.create(
                Code.create(1001),
                es,
                ResidenceType.SPAIN,
                VatNumber.create(es.code(), "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                regime,
                WithholdingRate.of(new BigDecimal("15.00")),
                taxInvestment,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(activities),
                null);
    }
}
