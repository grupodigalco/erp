package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomerEntityMapper#resolveTipcli(CustomerTypeName,
 * CustomerIdentification)}.
 *
 * <p>The mapper classifies a customer into one of five Wingest {@code tipcli}
 * codes ({@code COL}, {@code ORG}, {@code EMPP}, {@code DIS}, {@code DIS2},
 * {@code PAR}) from the customer type, the VAT regime and the activity set.
 * This file pins down the activity precedence: <strong>COL &gt; ORG &gt; EMPP
 * &gt; Particulares &gt; default PAR</strong>. A customer may carry several
 * activities ({@link Activity} is a {@code Set}), so the order matters when
 * Datom sends more than one.
 */
class CustomerEntityMapperTest {

    private static final String TIPCLI_COL = "COL";
    private static final String TIPCLI_ORG = "ORG";
    private static final String TIPCLI_EMPP = "EMPP";
    private static final String TIPCLI_PAR = "PAR";
    private static final String TIPCLI_DIS = "DIS";
    private static final String TIPCLI_DIS2 = "DIS2";

    // --------------------------------------------------------------------
    // Activity precedence (COL > ORG > EMPP > Particulares > PAR)
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("tipcli con múltiples actividades (precedencia COL > ORG > EMPP > PAR)")
    class ActivityPrecedence {

        @Test
        @DisplayName("COL gana sobre EMPP y Particulares")
        void colOverridesEmppAndParticulares() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("COL", "EMPP", "Particulares")));

            assertThat(tipcli).isEqualTo(TIPCLI_COL);
        }

        @Test
        @DisplayName("COL gana sobre ORG y EMPP")
        void colOverridesOrgAndEmpp() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("COL", "ORG", "EMPP")));

            assertThat(tipcli).isEqualTo(TIPCLI_COL);
        }

        @Test
        @DisplayName("COL gana sobre ORG y Particulares")
        void colOverridesOrgAndParticulares() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("ORG", "COL", "Particulares")));

            assertThat(tipcli).isEqualTo(TIPCLI_COL);
        }

        @Test
        @DisplayName("ORG gana sobre EMPP y Particulares")
        void orgOverridesEmppAndParticulares() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("ORG", "EMPP", "Particulares")));

            assertThat(tipcli).isEqualTo(TIPCLI_ORG);
        }

        @Test
        @DisplayName("EMPP cuando solo queda él (sin COL, ORG, Particulares)")
        void emppWhenOnlyEmpp() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("EMPP")));

            assertThat(tipcli).isEqualTo(TIPCLI_EMPP);
        }

        @Test
        @DisplayName("Particulares → PAR (sin COL, ORG, EMPP)")
        void particularesMapsToPar() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("Particulares")));

            assertThat(tipcli).isEqualTo(TIPCLI_PAR);
        }

        @Test
        @DisplayName("Actividad no reconocida → PAR (default)")
        void unknownActivityFallsBackToPar() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("Distribuidor")));

            assertThat(tipcli).isEqualTo(TIPCLI_PAR);
        }

        @Test
        @DisplayName("COL en cualquier posición del Set: precedencia no depende del orden de inserción")
        void colWinsRegardlessOfInsertionOrder() {
            String tipcliFirst = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("COL", "EMPP")));
            String tipcliLast = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R1"), List.of("EMPP", "COL")));

            assertThat(tipcliFirst).isEqualTo(TIPCLI_COL);
            assertThat(tipcliLast).isEqualTo(TIPCLI_COL);
        }
    }

    // --------------------------------------------------------------------
    // Distribución branch (sin cambios respecto al comportamiento previo)
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("tipcli con customerType Distribución (DIS / DIS2)")
    class DistribucionBranch {

        @Test
        @DisplayName("Distribución + R1 + taxInvestment → DIS2")
        void distribucionR1WithInvestmentIsDis2() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Distribución"),
                    identificationWithInvestment(VatRegime.of("R1"), true, false));

            assertThat(tipcli).isEqualTo(TIPCLI_DIS2);
        }

        @Test
        @DisplayName("Distribución + R2 + taxInvestment → DIS2")
        void distribucionR2WithInvestmentIsDis2() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Distribución"),
                    identificationWithInvestment(VatRegime.of("R2"), true, false));

            assertThat(tipcli).isEqualTo(TIPCLI_DIS2);
        }

        @Test
        @DisplayName("Distribución + R1 sin taxInvestment → DIS (no DIS2)")
        void distribucionR1WithoutInvestmentIsDis() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Distribución"),
                    identificationWithInvestment(VatRegime.of("R1"), false, false));

            assertThat(tipcli).isEqualTo(TIPCLI_DIS);
        }

        @Test
        @DisplayName("Distribución + régimen R3 → DIS (no DIS2 aunque haya taxInvestment)")
        void distribucionNonR1R2WithInvestmentIsDis() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Distribución"),
                    identificationWithInvestment(VatRegime.of("R3"), true, false));

            assertThat(tipcli).isEqualTo(TIPCLI_DIS);
        }

        @Test
        @DisplayName("Distribución se evalúa antes que el resto: si aplica, las actividades no importan")
        void distribucionOverridesActivityPrecedence() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Distribución"),
                    identification(VatRegime.of("R1"), List.of("COL", "ORG", "EMPP")));

            assertThat(tipcli).isEqualTo(TIPCLI_DIS);
        }
    }

    // --------------------------------------------------------------------
    // R2 branch sin Distribución
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("tipcli con régimen R2 (sin Distribución)")
    class R2Branch {

        @Test
        @DisplayName("R2 + cualquier actividad → EMPP (precedencia sobre actividades)")
        void r2OverridesActivityPrecedence() {
            String tipcli = CustomerEntityMapper.resolveTipcli(
                    customerType("Cualquier otro valor"),
                    identification(VatRegime.of("R2"), List.of("COL", "ORG")));

            assertThat(tipcli).isEqualTo(TIPCLI_EMPP);
        }
    }

    // --------------------------------------------------------------------
    // Helpers
    // --------------------------------------------------------------------

    private static CustomerTypeName customerType(String value) {
        return new CustomerTypeName(value);
    }

    private static CustomerIdentification identification(VatRegime regime,
                                                         List<String> activities) {
        return identificationWithInvestment(regime, false, true, activities);
    }

    private static CustomerIdentification identificationWithInvestment(VatRegime regime,
                                                                      boolean taxInvestment,
                                                                      boolean vatInvestment) {
        return identificationWithInvestment(regime, taxInvestment, vatInvestment, List.of("EMPP"));
    }

    private static CustomerIdentification identificationWithInvestment(VatRegime regime,
                                                                      boolean taxInvestment,
                                                                      boolean vatInvestment,
                                                                      List<String> activities) {
        Country es = Country.create("ES");
        return CustomerIdentification.create(
                Code.create(1001),
                es,
                ResidenceType.SPAIN,
                VatNumber.create(es, "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                regime,
                WithholdingRate.of(new java.math.BigDecimal("15.00")),
                taxInvestment,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(activities));
    }
}
