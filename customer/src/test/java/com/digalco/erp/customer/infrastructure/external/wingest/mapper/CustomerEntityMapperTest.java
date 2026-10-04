package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerEntityMapperTest {

    private static final String TIPCLI_COL = "COL";
    private static final String TIPCLI_ORG = "ORG";
    private static final String TIPCLI_EMPP = "EMPP";
    private static final String TIPCLI_PAR = "PAR";
    private static final String TIPCLI_DIS = "DIS";
    private static final String TIPCLI_DIS2 = "DIS2";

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

    @Nested
    @DisplayName("truncación de columnas varchar/char según límite DDL de Wingest")
    class TruncacionColumnas {

        private static final int NOM_MAX = 120;
        private static final int NOMCOM_MAX = 50;
        private static final int EMAIL_MAX = 100;
        private static final int PERCON_MAX = 50;
        private static final int CAL2_MAX = 100;
        private static final int POB_MAX = 50;
        private static final int ESTADO_MAX = 25;
        private static final int PAIS_MAX = 25;

        @Test
        @DisplayName("legalName > 120 chars → NOM truncado a 120")
        void legalNameOver120CharsTruncatesNom() {
            String longName = "X".repeat(NOM_MAX + 25);
            Customer input = aCustomer().withLegalName(longName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getNom())
                    .hasSize(NOM_MAX)
                    .isEqualTo(longName.substring(0, NOM_MAX));
        }

        @Test
        @DisplayName("legalName = 120 chars → NOM NO se trunca (idempotente cuando cabe)")
        void legalNameAt120CharsIsNotTruncated() {
            String exactName = "Y".repeat(NOM_MAX);
            Customer input = aCustomer().withLegalName(exactName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getNom()).isEqualTo(exactName);
        }

        @Test
        @DisplayName("tradeName > 50 chars → NOMCOM truncado a 50 (caso reportado)")
        void tradeNameOver50CharsTruncatesNomcom() {
            // Texto exacto del bug reportado por el usuario.
            String longTradeName = "Asociación Para La Prevención Del Cancer de Mama en Mujeres";
            Customer input = aCustomer().withTradeName(longTradeName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getNomcom())
                    .hasSize(NOMCOM_MAX)
                    .isEqualTo(longTradeName.substring(0, NOMCOM_MAX));
        }

        @Test
        @DisplayName("tradeName = 50 chars → NOMCOM NO se trunca")
        void tradeNameAt50CharsIsNotTruncated() {
            String exactTradeName = "Z".repeat(NOMCOM_MAX);
            Customer input = aCustomer().withTradeName(exactTradeName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getNomcom()).isEqualTo(exactTradeName);
        }

        @Test
        @DisplayName("email > 100 chars → EMAIL truncado a 100")
        void emailOver100CharsTruncatesEmail() {
            // 'a'.repeat(95) + '@x.io' = 100 → 5 extra para forzar el truncado.
            String longEmail = "a".repeat(EMAIL_MAX + 5) + "@x.io";
            Customer input = aCustomer().withEmail(longEmail).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getContact().getEmail())
                    .hasSize(EMAIL_MAX)
                    .isEqualTo(longEmail.substring(0, EMAIL_MAX));
        }

        @Test
        @DisplayName("concatContactName(first, last) > 50 chars → PERCON truncado a 50")
        void perconOver50CharsTruncates() {
            String longLast = "ApellidoMuyLargoQueSuperaConMuchoLosCincuentaCaracteresDePrueba";
            Customer input = aCustomer().withContactLastName(longLast).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getContact().getPercon())
                    .hasSize(PERCON_MAX)
                    .isEqualTo(("Juan " + longLast).substring(0, PERCON_MAX));
        }

        @Test
        @DisplayName("city > 100 chars → CAL2 truncado a 100")
        void cityOver100CharsTruncatesCal2() {
            String longCity = "C".repeat(CAL2_MAX + 30);
            Customer input = aCustomer().withCity(longCity).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());

            assertThat(entity.getAddress().getCal2())
                    .hasSize(CAL2_MAX)
                    .isEqualTo(longCity.substring(0, CAL2_MAX));
        }

        @Test
        @DisplayName("projection.city > 50 chars → POB truncado a 50")
        void projectionCityOver50CharsTruncatesPob() {
            String longProjectionCity = "P".repeat(POB_MAX + 20);
            Customer input = aCustomer().build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", longProjectionCity, "A Coruña", "España", "ES");

            var entity = CustomerEntityMapper.toEntity(input, "30", projection);

            assertThat(entity.getAddress().getPob())
                    .hasSize(POB_MAX)
                    .isEqualTo(longProjectionCity.substring(0, POB_MAX));
        }

        @Test
        @DisplayName("projection.province > 25 chars → ESTADO truncado a 25")
        void projectionProvinceOver25CharsTruncatesEstado() {
            String longProvince = "P".repeat(ESTADO_MAX + 10);
            Customer input = aCustomer().build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", "A Coruña", longProvince, "España", "ES");

            var entity = CustomerEntityMapper.toEntity(input, "30", projection);

            assertThat(entity.getAddress().getEstado())
                    .hasSize(ESTADO_MAX)
                    .isEqualTo(longProvince.substring(0, ESTADO_MAX));
        }

        @Test
        @DisplayName("projection.country > 25 chars → PAIS truncado a 25")
        void projectionCountryOver25CharsTruncatesPais() {
            String longCountry = "P".repeat(PAIS_MAX + 10);
            Customer input = aCustomer().build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", "A Coruña", "A Coruña", longCountry, "ES");

            var entity = CustomerEntityMapper.toEntity(input, "30", projection);

            assertThat(entity.getAddress().getPais())
                    .hasSize(PAIS_MAX)
                    .isEqualTo(longCountry.substring(0, PAIS_MAX));
        }

        @Test
        @DisplayName("truncación es idempotente: valores cortos pasan sin alterarse")
        void truncationIsIdempotentWhenAllValuesFit() {
            // Valores ya dentro del límite — el mapper no debe alterarlos.
            Customer input = aCustomer()
                    .withLegalName("EMPRESA TEST S.L.")
                    .withTradeName("EMPRESA TEST")
                    .withEmail("user@example.com")
                    .withCity("A Coruña")
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());

            assertThat(entity.getIdentification().getNom()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(entity.getIdentification().getNomcom()).isEqualTo("EMPRESA TEST");
            assertThat(entity.getContact().getEmail()).isEqualTo("user@example.com");
            assertThat(entity.getAddress().getCal2()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getPob()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getEstado()).isEqualTo("A Coruña");
            assertThat(entity.getAddress().getPais()).isEqualTo("España");
        }
    }

    @Nested
    @DisplayName("libre1 ← identification.tradeName (duplicado de nomcom para compat legacy)")
    class Libre1Mapping {

        private static final int LIBRE1_MAX = 50;

        @Test
        @DisplayName("tradeName corto → libre1 verbatim")
        void shortTradeNameMapsToLibre1Verbatim() {
            Customer input = aCustomer().withTradeName("Cafetería SA").build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getOthersFields().getLibre1()).isEqualTo("Cafetería SA");
        }

        @Test
        @DisplayName("tradeName > 50 chars → libre1 truncado a 50")
        void tradeNameOver50CharsTruncatesLibre1() {
            String longTradeName = "Asociación Para La Prevención Del Cancer de Mama en Mujeres";
            Customer input = aCustomer().withTradeName(longTradeName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getOthersFields().getLibre1())
                    .hasSize(LIBRE1_MAX)
                    .isEqualTo(longTradeName.substring(0, LIBRE1_MAX));
        }

        @Test
        @DisplayName("tradeName = 50 chars → libre1 NO se trunca (boundary)")
        void tradeNameAt50CharsIsNotTruncated() {
            String exactTradeName = "Z".repeat(LIBRE1_MAX);
            Customer input = aCustomer().withTradeName(exactTradeName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getOthersFields().getLibre1()).isEqualTo(exactTradeName);
        }

        @Test
        @DisplayName("tradeName = 51 chars → libre1 truncado a 50 (boundary estricto)")
        void tradeNameAt51CharsIsTruncatedTo50() {
            String fiftyOne = "Z".repeat(51);
            Customer input = aCustomer().withTradeName(fiftyOne).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getOthersFields().getLibre1())
                    .hasSize(LIBRE1_MAX)
                    .isEqualTo("Z".repeat(LIBRE1_MAX));
        }

        @Test
        @DisplayName("libre1 y nomcom reciben el mismo valor (duplicado consistente)")
        void libre1MatchesNomcom() {
            String tradeName = "X".repeat(75);
            Customer input = aCustomer().withTradeName(tradeName).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getOthersFields().getLibre1())
                    .as("libre1 mirrors the truncated nomcom (legacy compat)")
                    .isEqualTo(entity.getIdentification().getNomcom());
        }
    }

    @Nested
    @DisplayName("resolveCif y CIF_MAX (vatNumber → cif, cap del DDL)")
    class CifComposition {

        @Test
        @DisplayName("CIF_MAX = 20 — pin del cap del DDL en CustomerEntityIdentification.cif")
        void cifMaxIs20() {
            assertThat(CustomerEntityMapper.CIF_MAX).isEqualTo(20);
        }

        @Test
        @DisplayName("ES → cif = vatNumber.value() sin prefijo de país")
        void es_storesVatVerbatim() {
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678"));
            assertThat(cif).isEqualTo("B12345678");
        }

        @Test
        @DisplayName("PT → cif = 'PT' + vatNumber.value() (prefijo alfa-2)")
        void pt_prefixesCountryCode() {
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, "123456789"));
            assertThat(cif).isEqualTo("PT123456789");
        }

        @Test
        @DisplayName("IT → cif = 'IT' + vatNumber.value() (prefijo alfa-2)")
        void it_prefixesCountryCode() {
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("IT", "Italia"), ResidenceType.EU, "12345678901"));
            assertThat(cif).isEqualTo("IT12345678901");
        }

        @Test
        @DisplayName("vat ES de exactamente 20 chars → cif de 20 chars = CIF_MAX (no excede)")
        void esVatAtLimitFitsExactly() {
            String vat = "X".repeat(CustomerEntityMapper.CIF_MAX);
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(CustomerEntityMapper.CIF_MAX).isEqualTo(vat);
            assertThat(cif.length()).isLessThanOrEqualTo(CustomerEntityMapper.CIF_MAX);
        }

        @Test
        @DisplayName("vat ES de 21 chars → cif de 21 chars excede CIF_MAX (caso reportado)")
        void esVatOverLimitExceedsCap() {
            String vat = "X".repeat(CustomerEntityMapper.CIF_MAX + 1);
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("ES", "España"), ResidenceType.SPAIN, vat));
            assertThat(cif).hasSize(CustomerEntityMapper.CIF_MAX + 1);
            assertThat(cif.length()).isGreaterThan(CustomerEntityMapper.CIF_MAX);
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto de 21 chars excede CIF_MAX (prefijo suma 2)")
        void ptComposedVatExceedsCapEvenWhenVatFits() {
            String vat = "Y".repeat(19);
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(21).isEqualTo("PT" + vat);
            assertThat(cif.length()).isGreaterThan(CustomerEntityMapper.CIF_MAX);
        }

        @Test
        @DisplayName("vat PT de 18 chars → cif compuesto de 20 chars = CIF_MAX (no excede)")
        void ptComposedVatAtLimitFits() {
            String vat = "Y".repeat(18);
            String cif = CustomerEntityMapper.resolveCif(
                    identificationWithCountry(Country.create("PT", "Portugal"), ResidenceType.EU, vat));
            assertThat(cif).hasSize(CustomerEntityMapper.CIF_MAX).isEqualTo("PT" + vat);
            assertThat(cif.length()).isLessThanOrEqualTo(CustomerEntityMapper.CIF_MAX);
        }
    }

    @Nested
    @DisplayName("mapBillingType: códigos de 2 chars según el límite TIPFAC varchar(2)")
    class TipfacCodigos {

        @Test
        @DisplayName("DEPOSIT30 → 'D3' (no 'D30', que excede los 2 chars de TIPFAC)")
        void deposit30MapsToD3NotD30() {
            Customer input = aCustomer().withBillingType(BillingType.DEPOSIT30).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getCommercial().getTipfac())
                    .isEqualTo("D3")
                    .hasSize(2);
        }

        @Test
        @DisplayName("DAILY → 'DI'")
        void dailyMapsToDI() {
            Customer input = aCustomer().withBillingType(BillingType.DAILY).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getCommercial().getTipfac()).isEqualTo("DI");
        }

        @Test
        @DisplayName("WEEKLY → 'SE'")
        void weeklyMapsToSE() {
            Customer input = aCustomer().withBillingType(BillingType.WEEKLY).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getCommercial().getTipfac()).isEqualTo("SE");
        }

        @Test
        @DisplayName("MONTHLY → 'ME'")
        void monthlyMapsToME() {
            Customer input = aCustomer().withBillingType(BillingType.MONTHLY).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getCommercial().getTipfac()).isEqualTo("ME");
        }
    }

    @Nested
    @DisplayName("applyIdentification: residenceType → tipivacl2 (códigos Wingest)")
    class ApplyIdentificationTipivacl2 {

        @ParameterizedTest(name = "{0} → tipivacl2 = {1}")
        @CsvSource({
                "SPAIN,         1",
                "EU,            2",
                "NON_EU,        3",
                "CANARY_ISLANDS, 4"
        })
        @DisplayName("Cada valor de ResidenceType proyecta su código Wingest en tipivacl2")
        void residenceTypeMapsToTipivacl2(String residenceName, int expectedTipivacl2) {
            Customer input = aCustomer()
                    .withResidenceType(ResidenceType.valueOf(residenceName))
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getTipivacl2())
                    .isEqualTo(expectedTipivacl2);
        }

        @Test
        @DisplayName("ResidenceType null → tipivacl2 = 1 (SPAIN, fallback por defecto)")
        void nullResidenceTypeFallsBackToSpain() {
            Customer input = aCustomer()
                    .withResidenceType(null)
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("toDomain: tipivacl2 → ResidenceType (round-trip)")
    class ToDomainResidenceType {

        @ParameterizedTest(name = "tipivacl2 = {0} → {1}")
        @CsvSource({
                "1, SPAIN",
                "2, EU",
                "3, NON_EU",
                "4, CANARY_ISLANDS"
        })
        @DisplayName("Cada código Wingest reconstruye el valor del enum")
        void tipivacl2MapsToResidenceType(int tipivacl2, String expectedResidenceName) {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipivacl2(tipivacl2)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().residenceType())
                    .isEqualTo(ResidenceType.valueOf(expectedResidenceName));
        }

        @Test
        @DisplayName("tipivacl2 fuera de rango (0 / valores heredados) → SPAIN (default)")
        void outOfRangeTipivacl2FallsBackToSpain() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipivacl2(0)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().residenceType()).isEqualTo(ResidenceType.SPAIN);
        }
    }

    @Nested
    @DisplayName("resolveTipivacli: vatRegime → tipivacli (M / D / E)")
    class ApplyOthersFieldsTipivacli {

        @ParameterizedTest(name = "vatRegime \"{0}\" → tipivacli \"{1}\"")
        @CsvSource({
                // ----- Grupo 'D' (intracomunitario / recargo equivalencia / ISP) -----
                "C6, D",
                "R2, D",
                "S6, D",
                "V5, D",
                // ----- Grupo 'E' (exento / exportación / asimilados) -----
                "R3, E",
                "R4, E",
                "R5, E",
                "R6, E",
                "R8, E",
                "R9, E",
                "S2, E",
                "S7, E",
                "S8, E",
                "S9, E",
                "SB, E",
                "SC, E",
                "SD, E",
                "V2, E",
                // ----- Default 'M' (códigos no clasificados) -----
                "R1, M",
                "R7, M",
                "01, M",
                "AB, M"
        })
        @DisplayName("Cada código de vatRegime proyecta su letra Wingest")
        void vatRegimeMapsToTipivacli(String code, String expected) {
            assertThat(CustomerEntityMapper.resolveTipivacli(VatRegime.of(code)))
                    .isEqualTo(expected);
        }

        @Test
        @DisplayName("vatRegime null → tipivacli = 'M' (default fallback)")
        void nullVatRegimeMapsToM() {
            assertThat(CustomerEntityMapper.resolveTipivacli(null)).isEqualTo("M");
        }
    }

    @Nested
    @DisplayName("applyIdentification: vatRegime → identification.tipivacli (no othersFields)")
    class ApplyIdentificationTipivacli {

        @ParameterizedTest(name = "vatRegime \"{0}\" → identification.tipivacli \"{1}\"")
        @CsvSource({
                "C6, D",
                "R2, D",
                "S6, D",
                "V5, D",
                "R3, E",
                "R4, E",
                "R8, E",
                "SB, E",
                "SD, E",
                "R1, M"
        })
        @DisplayName("El mapeo completa el ciclo: VO → identification.tipivacli (no othersFields)")
        void vatRegimeEndsUpOnIdentification(String code, String expected) {
            Customer input = aCustomer()
                    .withVatRegime(VatRegime.of(code))
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getTipivacli())
                    .as("identification.tipivacli should hold the projected letter")
                    .isEqualTo(expected);
        }

        @Test
        @DisplayName("tipivacli NO aparece en othersFields tras el refactor (movido a identification)")
        void tipivacliNotOnOthersFieldsAnymore() {
            Customer input = aCustomer()
                    .withVatRegime(VatRegime.of("R1"))
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            // After the move, CustomerEntityOthersFields no longer declares a
            // `tipivacli` field/getter. Reflection lets us pin the contract
            // without depending on a removed symbol.
            assertThat(
                    java.util.Arrays.stream(
                            entity.getOthersFields().getClass().getDeclaredFields())
                            .anyMatch(f -> "tipivacli".equals(f.getName())))
                    .as("tipivacli must NOT live on othersFields anymore")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("applyIdentification: groupCode → codter (string Wingest)")
    class ApplyIdentificationCodter {

        @ParameterizedTest(name = "groupCode {0} → codter \"{1}\"")
        @CsvSource({
                "null,         ",            // placeholder — covered by dedicated test below
                "1,            1",
                "42,           42",
                "12345,        12345",
                "2147483647,   2147483647"
        })
        @DisplayName("Cada groupCode positivo proyecta su valor como string en codter")
        void groupCodeMapsToCodter(String codeToken, String expected) {
            // Skip the "null" placeholder — covered by the dedicated null test below.
            org.junit.jupiter.api.Assumptions.assumeFalse("null".equals(codeToken));
            com.digalco.erp.customer.domain.valueobjects.GroupCode groupCode =
                    com.digalco.erp.customer.domain.valueobjects.GroupCode.of(Integer.parseInt(codeToken));
            Customer input = aCustomer().withGroupCode(groupCode).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getCodter()).isEqualTo(expected);
        }

        @Test
        @DisplayName("groupCode null → codter = '' (default fallback, standalone cliente)")
        void nullGroupCodeMapsToEmpty() {
            Customer input = aCustomer().withGroupCode(null).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getCodter()).isEqualTo("");
        }

        @Test
        @DisplayName("codter NO aparece en othersFields tras el refactor (movido a identification)")
        void codterNotOnOthersFieldsAnymore() {
            Customer input = aCustomer().withGroupCode(null).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(
                    java.util.Arrays.stream(
                            entity.getOthersFields().getClass().getDeclaredFields())
                            .anyMatch(f -> "codter".equals(f.getName())))
                    .as("codter must NOT live on othersFields anymore")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("applyIdentification: esvies = (identificationType == NIF_IVA)")
    class ApplyIdentificationEsvies {

        @ParameterizedTest(name = "{0} → esvies = {1}")
        @CsvSource({
                "NIF_CIF_NIE,           false",
                "NIF_IVA,               true",
                "PASSPORT,              false",
                "OFFICIAL_DOCUMENT,     false",
                "RESIDENCE_CERTIFICATE, false",
                "OTHER_DOCUMENT,        false",
                "NOT_CENSUSED,          false"
        })
        @DisplayName("Sólo NIF_IVA produce esvies = true; el resto produce false")
        void identificationTypeMapsToEsvies(String typeName, boolean expectedIsvies) {
            Customer input = aCustomer()
                    .withIdentificationType(IdentificationType.valueOf(typeName))
                    .build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getIdentification().getEsvies()).isEqualTo(expectedIsvies);
        }

        @Test
        @DisplayName("esvies NO aparece en othersFields tras el refactor (movido a identification)")
        void esviesNotOnOthersFieldsAnymore() {
            Customer input = aCustomer().build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(
                    java.util.Arrays.stream(
                            entity.getOthersFields().getClass().getDeclaredFields())
                            .anyMatch(f -> "esvies".equals(f.getName())))
                    .as("esvies must NOT live on othersFields anymore")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("applyContact: tel1 = localNumber() — sin prefijo internacional")
    class ApplyContactTel1 {

        @Test
        @DisplayName("tel1 contiene sólo los dígitos locales (sin '+34', no \"prefix number\")")
        void tel1EsLocalSinPrefijo() {
            Customer input = aCustomer().build();

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            // El builder por defecto usa PhoneNumber.create("+34", "981123456")
            // — tel1 debe ser SÓLO "981123456" (post-ADR-011 + decisión
            //  "tel1 no lleva el prefijo" para evitar overflow con transportistas).
            assertThat(entity.getContact().getTel1()).isEqualTo("981123456");
            assertThat(entity.getContact().getTel1())
                    .as("tel1 must NOT contain the '+34' prefix anymore")
                    .doesNotContain("+34")
                    .doesNotContain("34 ");
        }

        @Test
        @DisplayName("contact == null → no toca el contact (no lanza NPE, deja defaults)")
        void contactNull_noTocada() {
            // Para construir un Customer con contact=null usamos el bypass
            // canónico del aggregate (ADR-007). Reutilizamos el CustomerBuilder
            // con contact explícitamente null vía un customer sin contact.
            Customer input = Customer.create(
                    aCustomer().build().identification(),
                    aCustomer().build().commercial(),
                    aCustomer().build().paymentMethod(),
                    aCustomer().build().billingAddress(),
                    null,                 // contact == null
                    aCustomer().build().registrationDate(),
                    null,
                    true);

            var entity = CustomerEntityMapper.toEntity(input, "30", null);

            assertThat(entity.getContact().getTel1())
                    .as("tel1 keeps the constructor default when contact is null")
                    .isEqualTo("");
        }
    }

    @Nested
    @DisplayName("applyPaymentMethod: intervalDays → pripag + numberOfPayments → numpag (instalment schedule)")
    class ApplyPaymentMethodInstallmentSchedule {

        @Test
        @DisplayName("Customer con intervalDays=30 y numberOfPayments=2 → pripag=30, numpag=2")
        void installmentPair_writtenToEntity() {
            Customer input = aCustomer()
                    .withIntervalDays(30)
                    .withNumberOfPayments(2)
                    .build();

            CustomerEntity entity = CustomerEntityMapper.toEntity(input, "01", null);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(2);
        }

        @Test
        @DisplayName("Customer sin intervalDays ni numberOfPayments → pripag=0, numpag=0 (DDL default)")
        void installmentPair_null_collapsedToZero() {
            Customer input = aCustomer().build();   // both null by default

            CustomerEntity entity = CustomerEntityMapper.toEntity(input, "01", null);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }

        @Test
        @DisplayName("intervalDays presente + numberOfPayments null → pripag=value, numpag=0 (independientes)")
        void onlyIntervalDays_written() {
            Customer input = aCustomer()
                    .withIntervalDays(30)
                    .withNumberOfPayments(null)
                    .build();

            CustomerEntity entity = CustomerEntityMapper.toEntity(input, "01", null);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("toDomain: pripag → intervalDays + numpag → numberOfPayments (Entity → Domain)")
    class ToDomainInstallmentSchedule {

        @Test
        @DisplayName("pripag=30 + numpag=2 → CustomerPaymentMethod con intervalDays=30, numberOfPayments=2")
        void installmentPair_reconstructed() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777771)
                    .withPripag(30)
                    .withNumpag(2)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.paymentMethod().intervalDays().value()).isEqualTo(30);
            assertThat(domain.paymentMethod().numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("pripag=0 + numpag=0 → CustomerPaymentMethod con intervalDays=null, numberOfPayments=null (DDL default 'ausente')")
        void installmentPair_zero_collapsedToNull() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777772)
                    .withPripag(0)
                    .withNumpag(0)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.paymentMethod().intervalDays()).isNull();
            assertThat(domain.paymentMethod().numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("pripag=0 + numpag=1 → numberOfPayments=1, intervalDays=null (independencia)")
        void onlyNumpag_one_reconstructed() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777773)
                    .withPripag(0)
                    .withNumpag(1)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.paymentMethod().intervalDays()).isNull();
            assertThat(domain.paymentMethod().numberOfPayments().value()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("applyOthersFields: obsint ← JSON del dominio (orden legacy)")
    class ApplyOthersFieldsObsint {

        @Test
        @DisplayName("caso feliz: obsint contiene las 11 claves en orden legacy con valores del dominio")
        void obsintCasoFeliz() throws Exception {
            Customer input = aCustomer().build();
            PostalCodeProjection projection = postalProjection();

            var entity = CustomerEntityMapper.toEntity(input, "30", projection);

            String obsint = entity.getOthersFields().getObsint();
            assertThat(obsint).isNotEmpty();
            // Parsear a LinkedHashMap — Jackson ObjectNode preserva orden de inserción.
            com.fasterxml.jackson.databind.ObjectMapper jackson = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            java.util.LinkedHashMap<String, String> json =
                    jackson.readValue(obsint, java.util.LinkedHashMap.class);

            // Orden legacy (fullname, company, nif, address, city, postcode, state, country, iso, email, phone)
            assertThat(new java.util.ArrayList<>(json.keySet()))
                    .containsExactly(
                            "fullname", "company", "nif", "address", "city", "postcode",
                            "state", "country", "iso", "email", "phone");

            // Valores (los del builder por defecto):
            //  - contact person first "Juan" last "Pérez"   → "Juan Pérez"
            //  - legalName "EMPRESA TEST S.L."              → company
            //  - vatNumber "B12345678"                      → nif
            //  - city "A Coruña"                            → city / address derived
            //  - postalCode "15010"                         → postcode
            //  - projection.province() "A Coruña"           → state
            //  - address.country().name() "España"          → country (Customer source, NO projection)
            //  - address.country().code().value() "ES"      → iso
            //  - email "user@example.com"                   → email
            //  - phone.subscriberNumber() "981123456"       → phone (sin prefijo)
            assertThat(json.get("fullname")).isEqualTo("Juan Pérez");
            assertThat(json.get("company")).isEqualTo("EMPRESA TEST S.L.");
            assertThat(json.get("nif")).isEqualTo("B12345678");
            assertThat(json.get("address")).startsWith("CL Calle Real");
            assertThat(json.get("city")).isEqualTo("A Coruña");
            assertThat(json.get("postcode")).isEqualTo("15010");
            assertThat(json.get("state")).isEqualTo("A Coruña");
            assertThat(json.get("country")).isEqualTo("España");
            assertThat(json.get("iso")).isEqualTo("ES");
            assertThat(json.get("email")).isEqualTo("user@example.com");
            assertThat(json.get("phone")).isEqualTo("981123456");
            assertThat(json.get("phone"))
                    .as("obsint.phone is the localNumber — no '+34' prefix")
                    .doesNotContain("+34");
        }

        @Test
        @DisplayName("billingAddress == null → obsint queda en \"\" (no-op, default del constructor)")
        void obsintDireccionNula() {
            Customer sinDireccion = Customer.create(
                    aCustomer().build().identification(),
                    aCustomer().build().commercial(),
                    aCustomer().build().paymentMethod(),
                    null,                 // billingAddress == null
                    aCustomer().build().contact(),
                    aCustomer().build().registrationDate(),
                    null,
                    true);

            var entity = CustomerEntityMapper.toEntity(sinDireccion, "30", null);

            assertThat(entity.getOthersFields().getObsint())
                    .as("obsint must stay '' when there is no billing address")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("contact == null → fullname/email/phone se serializan como \"\"; resto se mantiene")
        void obsintContactoNulo() throws Exception {
            Customer sinContacto = Customer.create(
                    aCustomer().build().identification(),
                    aCustomer().build().commercial(),
                    aCustomer().build().paymentMethod(),
                    aCustomer().build().billingAddress(),
                    null,                 // contact == null
                    aCustomer().build().registrationDate(),
                    null,
                    true);

            var entity = CustomerEntityMapper.toEntity(sinContacto, "30", postalProjection());

            String obsint = entity.getOthersFields().getObsint();
            com.fasterxml.jackson.databind.ObjectMapper jackson = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            java.util.LinkedHashMap<String, String> json =
                    jackson.readValue(obsint, java.util.LinkedHashMap.class);

            assertThat(json.get("fullname")).isEmpty();
            assertThat(json.get("email")).isEmpty();
            assertThat(json.get("phone")).isEmpty();
            assertThat(json.get("company")).isEqualTo("EMPRESA TEST S.L.");
            assertThat(json.get("country")).isEqualTo("España");
            assertThat(json.get("iso")).isEqualTo("ES");
        }

        @Test
        @DisplayName("state viene SIEMPRE del Customer (address.province()), NUNCA del projection")
        void obsintStateVieneDelDominio() throws Exception {
            // El builder crea Customer con province = "A Coruña" (default del
            // CustomerBuilder). El projection devuelve province = "A Coruña" también
            // (valor coincidente). obsint.state debe ser "A Coruña" — pero lo
            // importante es que el FUENTE es el Customer, no el projection.
            // Forzamos projection.province() = "Spagna" (un valor distinto)
            // y verificamos que obsint.state SIGUE siendo "A Coruña" — lo que
            // confirma que el projection no entra en la serialización de obsint.
            Customer input = aCustomer().build();
            PostalCodeProjection projectionSpagna =
                    new PostalCodeProjection("15010", "A Coruña", "Spagna", "Spagna", "ES");

            var entity = CustomerEntityMapper.toEntity(input, "30", projectionSpagna);

            String obsint = entity.getOthersFields().getObsint();
            com.fasterxml.jackson.databind.ObjectMapper jackson = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            java.util.LinkedHashMap<String, String> json =
                    jackson.readValue(obsint, java.util.LinkedHashMap.class);

            assertThat(json.get("state"))
                    .as("obsint.state uses Customer.province() (Datom source), NOT projection.province() (Wingest source)")
                    .isEqualTo("A Coruña");
        }

        @Test
        @DisplayName("country de obsint usa el nombre del dominio (Datom), NO el del projection (Wingest)")
        void obsintCountryVieneDeDominioNoDeEntity() throws Exception {
            // El builder crea address.country = Country.create("ES", "España").
            // El projection devuelve country "España" (mismo valor).
            // Forzamos projection.country = "Spagna" (italiano, como Wingest lo
            // almacenaría). obsint.country debe seguir siendo "España" porque
            // usamos el dominio, no el projection. Esto es la asimetría
            // documentada en ADR-011 §5.
            Customer input = aCustomer().build();
            PostalCodeProjection projectionSpagna =
                    new PostalCodeProjection("15010", "A Coruña", "A Coruña", "Spagna", "ES");

            var entity = CustomerEntityMapper.toEntity(input, "30", projectionSpagna);

            String obsint = entity.getOthersFields().getObsint();
            com.fasterxml.jackson.databind.ObjectMapper jackson = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            java.util.LinkedHashMap<String, String> json =
                    jackson.readValue(obsint, java.util.LinkedHashMap.class);

            assertThat(json.get("country"))
                    .as("obsint.country uses Country.name from the domain, not projection.country")
                    .isEqualTo("España");
        }

        @Test
        @DisplayName("JSON > 1 048 576 chars → obsint queda truncado a OBSINT_MAX (varchar(MAX))")
        void obsintTruncadoAlMaximo() throws Exception {
            // Forzamos un legalName enorme (120 es el cap de NOM pero obsint no
            // comparte esa restricción; usamos un legalName de 800k chars para
            // superar el cap de OBSINT_MAX junto con los demás campos).
            String legalNameEnorme = "X".repeat(800_000);
            Customer input = aCustomer().withLegalName(legalNameEnorme).build();

            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());

            String obsint = entity.getOthersFields().getObsint();
            assertThat(obsint.length())
                    .as("obsint must be truncated to varchar(MAX) = 1048576")
                    .isLessThanOrEqualTo(1_048_576);
            // Aún debe ser JSON parseable (el truncado corta por la mitad de una
            // clave o un valor, pero el resultado sigue siendo texto).
            assertThat(obsint).isNotEmpty();
        }
    }

@Nested
    @DisplayName("applyOthersFields: coddiv ← commercial.currency() (mapping Wingest)")
    class ApplyOthersFieldsCoddiv {

        @Test
        @DisplayName("Currency.EUR → coddiv = '   ' (tres espacios — DDL empty-sentinel para base currency)")
        void eurMapsToThreeSpaces() {
            Customer input = aCustomer()
                    .withCurrency(com.digalco.erp.customer.domain.valueobjects.Currency.EUR)
                    .build();
            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());
            assertThat(entity.getOthersFields().getCoddiv())
                    .as("EUR must be the empty-sentinel (three spaces) — matches DDL DEFAULT ''")
                    .isEqualTo("   ");
        }

        @Test
        @DisplayName("Currency.USD → coddiv = '002'")
        void usdMapsTo002() {
            Customer input = aCustomer()
                    .withCurrency(com.digalco.erp.customer.domain.valueobjects.Currency.USD)
                    .build();
            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());
            assertThat(entity.getOthersFields().getCoddiv())
                    .as("USD maps to Wingest code '002'")
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("Currency.GBP → coddiv = '003'")
        void gbpMapsTo003() {
            Customer input = aCustomer()
                    .withCurrency(com.digalco.erp.customer.domain.valueobjects.Currency.GBP)
                    .build();
            var entity = CustomerEntityMapper.toEntity(input, "30", postalProjection());
            assertThat(entity.getOthersFields().getCoddiv())
                    .as("GBP maps to Wingest code '003'")
                    .isEqualTo("003");
        }

        @Test
        @DisplayName("resolveCoddiv is package-private and maps every declared Currency value")
        void resolveCoddivCoversAllEnumValues() {
            // Confirms the helper covers the full enum exhaustively — guards
            // against future Currency additions forgetting to update the
            // mapper.
            for (com.digalco.erp.customer.domain.valueobjects.Currency c :
                    com.digalco.erp.customer.domain.valueobjects.Currency.values()) {
                String wingestCode = CustomerEntityMapper.resolveCoddiv(c);
                assertThat(wingestCode)
                        .as("resolveCoddiv(%s) must return a non-null, 3-char Wingest code", c)
                        .isNotNull()
                        .hasSize(3);
            }
        }
    }

    // --------------------------------------------------------------------
    // toDomain: FECALT (Wingest audit column) → registrationDate (domain VO)
    //
    // The read path derives registrationDate from the persisted FECALT
    // value, satisfying the new "registrationDate is mandatory" invariant
    // (every Wingest row has FECALT NOT NULL). This closes the long-standing
    // "derivation from fecalt is future work" TODO at CustomerEntityMapper
    // line 310 (see the customer-registrationdate-required-and-ts-stamping
    // change). The mapper uses the bypass canonical constructor
    // (`new RegistrationDate(dateTime)`), preserving ADR-007's read-path
    // discipline (no validation re-run on already-stored data).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: fecalt → registrationDate (Entity → Domain)")
    class ToDomainRegistrationDate {

        @Test
        @DisplayName("fecalt persisted on the entity projects into customer.registrationDate().dateTime().value()")
        void toDomain_derives_registrationDate_from_fecalt_column() {
            LocalDateTime stored = LocalDateTime.of(2024, 6, 15, 9, 30);
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777774)
                    .withFecalt(stored)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.registrationDate())
                    .as("toDomain must project othersFields.fecalt into the domain RegistrationDate")
                    .isNotNull();
            assertThat(domain.registrationDate().dateTime())
                    .as("RegistrationDate carries the raw fecalt value verbatim (no validation re-run on the read path)")
                    .isNotNull();
            assertThat(domain.registrationDate().dateTime().value())
                    .isEqualTo(stored);
        }

        @Test
        @DisplayName("toDomain uses the bypass canonical constructor on RegistrationDate (future-timestamp tolerance preserved)")
        void toDomain_usesBypass_preservesFutureTolerance() {
            // The Mother defaults the constructor's `ts` and `fecalt` to
            // LocalDateTime.now() at entity-build time; force a future
            // FECALT to confirm the read path does NOT re-run
            // RegistrationDate.of(...) (that would reject the value).
            LocalDateTime future = LocalDateTime.now().plusYears(50);
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777775)
                    .withFecalt(future)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.registrationDate().dateTime().value())
                    .as("read path tolerates a future FECALT — only RegistrationDate.of() rejects future timestamps")
                    .isEqualTo(future);
        }
    }

    // --------------------------------------------------------------------
    // toDomain: OBS (Wingest notes column) → notes (domain nullable string)
    //
    // The read path derives `customer.notes()` from the persisted OBS value
    // when non-blank. A blank OBS (DDL default, never written) collapses to
    // null — distinct from the apply path which writes "" for null notes.
    // The mapper uses an explicit blank-check, NOT `MappingUtils.nz(...)`,
    // because nz would coerce blank back to "" and surface that to Datom
    // (no semantic difference for them, but the discipline is preserved).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: obs → notes (Entity → Domain)")
    class ToDomainNotes {

        @Test
        @DisplayName("OBS persisted with content projects into customer.notes()")
        void toDomain_derives_notes_from_obs_column() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8000001)
                    .withObs("Cliente VIP, contactar por la mañana")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.notes())
                    .as("toDomain must project othersFields.obs into the domain notes field when non-blank")
                    .isEqualTo("Cliente VIP, contactar por la mañana");
        }

        @Test
        @DisplayName("OBS blank collapses to null (DDL default / never written)")
        void toDomain_blank_obs_collapses_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8000002)
                    .withObs("")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.notes())
                    .as("OBS blank must NOT surface as empty string — collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("OBS whitespace-only collapses to null")
        void toDomain_whitespace_obs_collapses_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8000003)
                    .withObs("   ")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.notes())
                    .as("Whitespace-only OBS must collapse to null (treat as 'no notes')")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // toDomain: contact (tel1, email, percon) → CustomerContact
    //
    // The read path rebuilds CustomerContact from the contact embeddable.
    // The percon column is a one-way concatenation of firstName + lastName
    // — Wingest is not the source of truth so the inverse keeps the whole
    // string as firstName and leaves lastName null (per user decision
    // 2026-10-04). The phone prefix is dropped (ADR-011 §3.1: the bridge
    // does NOT maintain a country-prefix map); only the local subscriber
    // number survives verbatim. Email uses the bypass canonical so legacy
    // values that would fail Email.create's regex still round-trip.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: contact columns → CustomerContact")
    class ToDomainContact {

        @Test
        @DisplayName("Full contact: firstName = PERCON (whole string), lastName = null, phone.prefix = null")
        void toDomain_fullContact_buildsContactWithWholeContactPhraseAsFirstName() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100001)
                    .withTel1("981123456")
                    .withEmail("contacto@empresa.es")
                    .withPercon("Juan Pérez")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.contact())
                    .as("Contact must be non-null when contact embeddable has data")
                    .isNotNull();
            assertThat(domain.contact().contactPersonFirstName().value())
                    .as("PERCON is one-way concat — the whole string lands on firstName, no decomposition")
                    .isEqualTo("Juan Pérez");
            assertThat(domain.contact().contactPersonLastName())
                    .as("lastName stays null on the read path — decomposition rejected")
                    .isNull();
            assertThat(domain.contact().phone().prefix())
                    .as("phone.prefix() is always null on read (ADR-011 §3.1)")
                    .isNull();
            assertThat(domain.contact().phone().localNumber())
                    .as("phone.localNumber() returns tel1 verbatim")
                    .isEqualTo("981123456");
            assertThat(domain.contact().email().value())
                    .as("Email carries the persisted value verbatim")
                    .isEqualTo("contacto@empresa.es");
        }

        @Test
        @DisplayName("DDL-default blank fields build empty sub-VOs without throwing (legacy tolerance)")
        void toDomain_blankContactFields_buildEmptySubVOs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100002)
                    .withTel1("")
                    .withEmail("")
                    .withPercon("")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.contact()).isNotNull();
            assertThat(domain.contact().phone().prefix()).isNull();
            assertThat(domain.contact().phone().localNumber())
                    .as("blank tel1 maps to empty subscriberNumber (no crash, no null)")
                    .isEqualTo("");
            assertThat(domain.contact().email().value())
                    .as("blank email maps to empty Email.value (no crash)")
                    .isEqualTo("");
            assertThat(domain.contact().contactPersonFirstName().value())
                    .as("blank percon maps to empty firstName (no crash)")
                    .isEqualTo("");
            assertThat(domain.contact().contactPersonLastName()).isNull();
        }
    }

    // --------------------------------------------------------------------
    // toDomain: address (cal1, cal2, codpos, projection) → CustomerAddress
    //
    // The read path rebuilds CustomerAddress from the address embeddable.
    // cal1 is a one-way concatenation of street-type/name/number/floor/
    // apartment — Wingest is not the source of truth so the inverse keeps
    // the whole string as streetName and leaves all other street-side
    // sub-VOs null (user decision 2026-10-04). cal2/codpos map to city/
    // postalCode. Province and country come from PostalCodeProjection when
    // available, falling back to entity.address.estado/pais otherwise
    // (legacy data without a projection).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: address columns → CustomerAddress")
    class ToDomainAddress {

        @Test
        @DisplayName("Full address + ES projection: country/province from projection, streetName = cal1, all other street sub-VOs null")
        void toDomain_fullAddress_withProjection_buildsAddressWithProjectionCountry() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200001)
                    .withCal1("PZ Mayor, 12, 1º A")
                    .withCal2("Madrid")
                    .withCodpos("28013")
                    .withPob("Madrid")
                    .withEstado("Madrid")
                    .withPais("España")
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "28013", "Madrid", "Madrid", "España", "ES");

            Customer domain = CustomerEntityMapper.toDomain(entity, projection);

            assertThat(domain.billingAddress())
                    .as("billingAddress must be non-null when address embeddable has data")
                    .isNotNull();
            assertThat(domain.billingAddress().streetName().value())
                    .as("cal1 maps whole to streetName (no decomposition)")
                    .isEqualTo("PZ Mayor, 12, 1º A");
            assertThat(domain.billingAddress().streetType())
                    .as("streetType stays null on the read path")
                    .isNull();
            assertThat(domain.billingAddress().streetNumber())
                    .as("streetNumber stays null on the read path")
                    .isNull();
            assertThat(domain.billingAddress().floor())
                    .as("floor stays null on the read path")
                    .isNull();
            assertThat(domain.billingAddress().apartment())
                    .as("apartment stays null on the read path")
                    .isNull();
            assertThat(domain.billingAddress().city().value())
                    .as("cal2 maps to city verbatim")
                    .isEqualTo("Madrid");
            assertThat(domain.billingAddress().postalCode().value())
                    .as("codpos maps to postalCode verbatim")
                    .isEqualTo("28013");
            assertThat(domain.billingAddress().province().value())
                    .as("province comes from PostalCodeProjection.province()")
                    .isEqualTo("Madrid");
            assertThat(domain.billingAddress().country().code().value())
                    .as("country code comes from PostalCodeProjection.countryCode()")
                    .isEqualTo("ES");
            assertThat(domain.billingAddress().country().name())
                    .as("country name comes from PostalCodeProjection.country()")
                    .isEqualTo("España");
        }

        @Test
        @DisplayName("Full address + null projection: country/code = 'ES' placeholder, country.name = entity.address.pais, province = entity.address.estado")
        void toDomain_fullAddress_withoutProjection_fallsBackToAddressColumns() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200002)
                    .withCal1("CL Sol 5")
                    .withCal2("Barcelona")
                    .withCodpos("08001")
                    .withPob("Barcelona")
                    .withEstado("Barcelona")
                    .withPais("España")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.billingAddress()).isNotNull();
            assertThat(domain.billingAddress().streetName().value()).isEqualTo("CL Sol 5");
            assertThat(domain.billingAddress().city().value()).isEqualTo("Barcelona");
            assertThat(domain.billingAddress().postalCode().value()).isEqualTo("08001");
            assertThat(domain.billingAddress().province().value())
                    .as("province falls back to entity.address.estado when projection is null")
                    .isEqualTo("Barcelona");
            assertThat(domain.billingAddress().country().code().value())
                    .as("country code falls back to 'ES' placeholder when projection is null")
                    .isEqualTo("ES");
            assertThat(domain.billingAddress().country().name())
                    .as("country name falls back to entity.address.pais when projection is null")
                    .isEqualTo("España");
        }

        @Test
        @DisplayName("Blank address columns build empty sub-VOs without throwing (legacy tolerance)")
        void toDomain_blankAddressColumns_buildEmptySubVOs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200003)
                    .withCal1("")
                    .withCal2("")
                    .withCodpos("")
                    .withPob("")
                    .withEstado("")
                    .withPais("")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.billingAddress()).isNotNull();
            assertThat(domain.billingAddress().streetName().value())
                    .as("blank cal1 maps to empty streetName (no crash)")
                    .isEqualTo("");
            assertThat(domain.billingAddress().city().value()).isEqualTo("");
            assertThat(domain.billingAddress().postalCode().value()).isEqualTo("");
            assertThat(domain.billingAddress().province().value()).isEqualTo("");
        }
    }

    // --------------------------------------------------------------------
    // toDomain: Country ← PostalCodeProjection (alpha-2 + name)
    //
    // El bloque de identificación hoy hardcodea `new Country(new CountryCode("ES"), null)`.
    // El fix para esta iteración: cuando se pasa una PostalCodeProjection, el
    // mapper construye el Country desde sus campos `countryCode()` (alfa-2) y
    // `country()` (nombre). Cuando la proyección es null (cliente sin dirección
    // de facturación, o el lookup falló en legacy data), cae a un fallback:
    //   - countryCode = "ES" (placeholder — la entidad no almacena el código alfa-2)
    //   - countryName = entity.address.pais si está persistido y no vacío, sino null
    //
    // Tests adicionales (resolveCountryCode, VatNumber desde cif) están fuera
    // del scope de esta iteración y se cubren en M9 / futuras sesiones.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: Country ← PostalCodeProjection.countryCode/country")
    class ToDomainCountry {

        @Test
        @DisplayName("PostalCodeProjection ES → Country(code='ES', name='España')")
        void projectionEs_buildsSpain() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000101)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", "A Coruña", "A Coruña", "España", "ES");

            Customer domain = CustomerEntityMapper.toDomain(entity, projection);

            assertThat(domain.identification().country().code().value()).isEqualTo("ES");
            assertThat(domain.identification().country().name()).isEqualTo("España");
        }

        @Test
        @DisplayName("PostalCodeProjection PT → Country(code='PT', name='Portugal')")
        void projectionPt_buildsPortugal() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000102)
                    .withCif("PT123456789")
                    .withTipivacl2(2)
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "1000-001", "Lisboa", "Lisboa", "Portugal", "PT");

            Customer domain = CustomerEntityMapper.toDomain(entity, projection);

            assertThat(domain.identification().country().code().value()).isEqualTo("PT");
            assertThat(domain.identification().country().name()).isEqualTo("Portugal");
        }

        @Test
        @DisplayName("PostalCodeProjection null + dirección vacía → fallback ES / null name (placeholder)")
        void projectionNull_emptyAddress_buildsSpainPlaceholder() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000103)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            // El Mother por defecto tiene una dirección poblada — la vaciamos
            // para simular un cliente sin dirección de facturación.
            entity.getAddress().setCal1("");
            entity.getAddress().setCal2("");
            entity.getAddress().setCodpos("");
            entity.getAddress().setPob("");
            entity.getAddress().setEstado("");
            entity.getAddress().setPais("");
            entity.getAddress().setUsuprop("");

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().country().code().value())
                    .as("Without a projection and without a persisted address, the code is the ES placeholder")
                    .isEqualTo("ES");
            assertThat(domain.identification().country().name())
                    .as("Without a projection and without a persisted address, the name is null")
                    .isNull();
        }

        @Test
        @DisplayName("PostalCodeProjection null + dirección con pais persistido → fallback a entity.address.pais")
        void projectionNull_addressWithPais_fallsBackToEntityPais() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000104)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            // La dirección del Mother viene con pais="ESPAÑA" — simulamos una
            // entidad escrita hace tiempo cuyo lookup postal ya no existe.
            assertThat(entity.getAddress().getPais()).isEqualTo("ESPAÑA");

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().country().code().value())
                    .as("Without a projection the code stays the ES placeholder — the entity doesn't store the alpha-2")
                    .isEqualTo("ES");
            assertThat(domain.identification().country().name())
                    .as("Without a projection we fall back to the persisted address.pais")
                    .isEqualTo("ESPAÑA");
        }

        @Test
        @DisplayName("PostalCodeProjection presente SIEMPRE gana sobre entity.address.pais (Wingest es la fuente)")
        void projectionAlwaysWinsOverEntityPais() {
            // Datom y Wingest pueden discrepar en el nombre del país. Cuando
            // hay proyección, el mapper usa SIEMPRE el nombre de Wingest — la
            // dirección persistida en la entidad es un remanente del write path
            // anterior y puede estar desactualizada.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000105)
                    .withCif("FR12345678901")
                    .withTipivacl2(2)
                    .build();
            entity.getAddress().setPais("ESPAÑA");  // remanente stale
            PostalCodeProjection projection = new PostalCodeProjection(
                    "75001", "Paris", "Île-de-France", "France", "FR");

            Customer domain = CustomerEntityMapper.toDomain(entity, projection);

            assertThat(domain.identification().country().code().value())
                    .as("The projection is the source for the alpha-2 code when present")
                    .isEqualTo("FR");
            assertThat(domain.identification().country().name())
                    .as("The projection's country name wins over the stale entity.address.pais")
                    .isEqualTo("France");
        }
    }

    // --------------------------------------------------------------------
    // applyOthersFields stamps `ts` with LocalDateTime.now() on every save
    //
    // The mapper always writes the audit timestamp at write time (per the
    // interpretation-B convention): the entity constructor's `ts = now()`
    // is only a NOT NULL safety net, the `applyOthersFields` call is the
    // authoritative stamp. These two tests pin both halves of the contract:
    //   (a) the post-apply ts sits between the captures around the call,
    //       proving the mapper stamped (not the constructor default);
    //   (b) two consecutive applies on fresh entities produce strictly
    //       increasing ts values, proving the stamp refreshes on every
    //       call (the user's "última modificación" semantics).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("applyOthersFields: ts = LocalDateTime.now() (stamp at every save)")
    class ApplyOthersFieldsTs {

        @Test
        @DisplayName("ts after apply sits between the before/after captures (mapper-stamped, not constructor default)")
        void tsStampedAtApply() throws Exception {
            // Capture a "pre-construct" wall clock; the entity constructor
            // will set ts to roughly this instant. Sleep a measurable gap so
            // a mapper-stamped ts (after the gap) is distinguishable from a
            // constructor-default ts (before the gap).
            LocalDateTime preConstruct = LocalDateTime.now();
            CustomerEntity entity = new CustomerEntity();
            // 5 ms is enough — LocalDateTime.now() has ms-or-better precision
            // on every JDK we support; the gap must be wide enough that the
            // JPA-thread monotonic clock has advanced.
            Thread.sleep(5);
            LocalDateTime preApply = LocalDateTime.now();

            Customer input = aCustomer().build();
            CustomerEntityMapper.applyOthersFields(entity, input);

            LocalDateTime postApply = LocalDateTime.now();

            assertThat(entity.getOthersFields().getTs())
                    .as("ts must be stamped by applyOthersFields (>= preApply) — "
                            + "if it stayed at the constructor default (< preApply), "
                            + "the bridge silently persists stale timestamps")
                    .isAfterOrEqualTo(preApply)
                    .isBeforeOrEqualTo(postApply)
                    // Also guard against the constructor-default case: the
                    // pre-construct capture is strictly before the gap.
                    .isAfter(preConstruct.plus(4, java.time.temporal.ChronoUnit.MILLIS));
        }

        @Test
        @DisplayName("two consecutive applies on fresh entities produce strictly increasing ts (refresh on every save)")
        void tsRefreshesOnEveryApply() throws Exception {
            CustomerEntity first = new CustomerEntity();
            CustomerEntity second = new CustomerEntity();

            Customer input = aCustomer().build();
            CustomerEntityMapper.applyOthersFields(first, input);
            // 5 ms gap so the wall clock advances measurably between the
            // two stamps.
            Thread.sleep(5);
            CustomerEntityMapper.applyOthersFields(second, input);

            LocalDateTime firstTs = first.getOthersFields().getTs();
            LocalDateTime secondTs = second.getOthersFields().getTs();

            assertThat(secondTs)
                    .as("each applyOthersFields must stamp ts freshly — "
                            + "second stamp >= first stamp + the sleep gap, "
                            + "matching the 'última modificación' semantics")
                    .isAfter(firstTs);
        }
    }

    // --------------------------------------------------------------------
    // Bloque 1 — huecos de cobertura en helpers privados
    //
    // Cinco helpers privados (mapAgent, resolveTippor, concatStreet,
    // concatContactName, buildUsuprop) y un helper package-private
    // (resolveGroupCode) del mapper no tenían cobertura directa. Este
    // bloque los ejercita a través de los seams package-private
    // (applyCommercial, applyAddress, applyContact) cuando el helper
    // es privado, o invocando directamente cuando es package-private.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("M5 — applyCommercial: agent → codrep (case-insensitive + null/unknown fallback)")
    class MapAgent {

        @ParameterizedTest(name = "agent \"{0}\" → codrep = {1}")
        @CsvSource({
                "digalco, 102",
                "zoca,    111",
                "digamac, 107",
                "prost,   103",
                "ZOCA,    111",
                "Zoca,    111"
        })
        @DisplayName("Cada agente conocido proyecta su codrep; case-insensitive")
        void knownAgentMapsToExpectedCodrep(String agentName, int expectedCodrep) {
            CustomerEntity entity = applyCommercialWithAgent(agentName);

            assertThat(entity.getCommercial().getCodrep())
                    .as("AgentName '%s' must map to codrep %d (case-insensitive)", agentName, expectedCodrep)
                    .isEqualTo(expectedCodrep);
        }

        @Test
        @DisplayName("Agente desconocido ('acme') → codrep = 4 (DEFAULT_CODREP fallback)")
        void unknownAgentFallsBackToDefault() {
            CustomerEntity entity = applyCommercialWithAgent("acme");

            assertThat(entity.getCommercial().getCodrep())
                    .as("Any name not in {digalco, zoca, digamac, prost} must collapse to the default codrep 4")
                    .isEqualTo(4);
        }

        @Test
        @DisplayName("Agente null → codrep = 4 (DEFAULT_CODREP fallback)")
        void nullAgentFallsBackToDefault() {
            CustomerEntity entity = applyCommercialWithAgent(null);

            assertThat(entity.getCommercial().getCodrep())
                    .as("A null agent must collapse to the default codrep 4 — no NPE, no special branch")
                    .isEqualTo(4);
        }
    }

    @Nested
    @DisplayName("M6 — applyCommercial: tippor (shippingService override > transportType fallback)")
    class ResolveTippor {

        @Test
        @DisplayName("'Recogerán' gana sobre transportType.DUE → 'Recogerán'")
        void recogeranOverridesTransportType() {
            CustomerEntity entity = applyCommercialWithTippor(
                    TransportType.DUE, ShippingServiceName.create("Recogerán"));

            assertThat(entity.getCommercial().getTippor())
                    .as("TIPPOR_RECOGERAN override must win regardless of transportType")
                    .isEqualTo("Recogerán");
        }

        @Test
        @DisplayName("'Recogen en Agencia' gana sobre transportType.PAID → 'Recogen en Agencia'")
        void recogenEnAgenciaOverridesTransportType() {
            CustomerEntity entity = applyCommercialWithTippor(
                    TransportType.PAID, ShippingServiceName.create("Recogen en Agencia"));

            assertThat(entity.getCommercial().getTippor())
                    .as("TIPPOR_RECOGEN_AGENCIA override must win regardless of transportType")
                    .isEqualTo("Recogen en Agencia");
        }

        @Test
        @DisplayName("Servicio normal + transportType.PAID → 'Portes Pagados'")
        void paidWithNormalServiceMapsToPortesPagados() {
            CustomerEntity entity = applyCommercialWithTippor(
                    TransportType.PAID, ShippingServiceName.create("Servicio Normal"));

            assertThat(entity.getCommercial().getTippor()).isEqualTo("Portes Pagados");
        }

        @Test
        @DisplayName("Servicio normal + transportType.DUE → 'Portes Debidos'")
        void dueWithNormalServiceMapsToPortesDebidos() {
            CustomerEntity entity = applyCommercialWithTippor(
                    TransportType.DUE, ShippingServiceName.create("Servicio Normal"));

            assertThat(entity.getCommercial().getTippor()).isEqualTo("Portes Debidos");
        }

        @Test
        @DisplayName("Shipping service null + transportType.PAID → 'Portes Pagados' (null fallback)")
        void nullShippingServiceFallsBackToTransport() {
            CustomerEntity entity = applyCommercialWithTippor(TransportType.PAID, null);

            assertThat(entity.getCommercial().getTippor())
                    .as("A null ShippingServiceName must collapse to the transportType-driven boilerplate")
                    .isEqualTo("Portes Pagados");
        }
    }

    @Nested
    @DisplayName("M7a — applyAddress: concatStreet (cal1 composición + truncado a 100)")
    class ConcatStreet {

        @Test
        @DisplayName("5 campos presentes → 'PZ Mayor, 12, 1º A' (piso y apartamento separados por espacio)")
        void allFiveFieldsComposeCorrectly() {
            String cal1 = applyAddressCal1("PZ", "Mayor", "12", "1º", "A");

            assertThat(cal1).isEqualTo("PZ Mayor, 12, 1º A");
        }

        @Test
        @DisplayName("Solo tipo + nombre → 'CL Real' (sin comas huérfanas)")
        void onlyTypeAndName() {
            String cal1 = applyAddressCal1("CL", "Real", null, null, null);

            assertThat(cal1)
                    .as("When only type+name are present, the helper must NOT emit a trailing separator")
                    .isEqualTo("CL Real");
        }

        @Test
        @DisplayName("Solo número → 'Real, 6'")
        void onlyNumber() {
            String cal1 = applyAddressCal1(null, "Real", "6", null, null);

            assertThat(cal1).isEqualTo("Real, 6");
        }

        @Test
        @DisplayName("Solo piso → 'Real, 4º'")
        void onlyFloor() {
            String cal1 = applyAddressCal1(null, "Real", null, "4º", null);

            assertThat(cal1).isEqualTo("Real, 4º");
        }

        @Test
        @DisplayName("Solo apartamento sin piso → 'Real, E'")
        void onlyApartmentWithoutFloor() {
            String cal1 = applyAddressCal1(null, "Real", null, null, "E");

            assertThat(cal1)
                    .as("Apartment without floor must take the number-style separator (', ')")
                    .isEqualTo("Real, E");
        }

        @Test
        @DisplayName("Piso y apartamento juntos → 'Real, 4º E' (separados por espacio, no coma)")
        void floorAndApartmentSeparatedBySpace() {
            String cal1 = applyAddressCal1(null, "Real", null, "4º", "E");

            assertThat(cal1)
                    .as("When both floor and apartment are present, they are joined by a single space (no comma)")
                    .isEqualTo("Real, 4º E");
        }

        @Test
        @DisplayName("Nombre de calle de 105 chars → cal1 truncado a exactamente 100")
        void cal1TruncatedTo100Chars() {
            String longName = "X".repeat(105);
            String cal1 = applyAddressCal1(null, longName, null, null, null);

            assertThat(cal1)
                    .as("concatStreet caps cal1 at the DDL varchar(100) — substring(0, 100)")
                    .hasSize(100)
                    .isEqualTo("X".repeat(100));
        }
    }

    @Nested
    @DisplayName("M7b — applyContact: concatContactName (percon composición + truncado a 50)")
    class ConcatContactName {

        @Test
        @DisplayName("Nombre y apellido presentes → 'Juan Pérez' (separados por un solo espacio)")
        void firstAndLastConcatWithSpace() {
            String percon = applyContactPercon("Juan", "Pérez");

            assertThat(percon).isEqualTo("Juan Pérez");
        }

        @Test
        @DisplayName("Apellido en blanco (' ') → 'Juan' (colapsa al first name, sin trailing space)")
        void blankLastCollapsesToFirstOnly() {
            String percon = applyContactPercon("Juan", " ");

            assertThat(percon)
                    .as("A blank last name must NOT leave a trailing space — collapse to first verbatim")
                    .isEqualTo("Juan");
        }

        @Test
        @DisplayName("Apellido vacío ('') → 'Juan'")
        void emptyLastCollapsesToFirstOnly() {
            String percon = applyContactPercon("Juan", "");

            assertThat(percon)
                    .as("An empty last name must collapse to first verbatim (matches the blank branch)")
                    .isEqualTo("Juan");
        }

        @Test
        @DisplayName("first+last > 50 chars → percon truncado a exactamente 50 (PERCON_MAX)")
        void perconTruncatedTo50Chars() {
            String longFirst = "a".repeat(60);
            String percon = applyContactPercon(longFirst, "b");

            assertThat(percon)
                    .as("percon must be truncated to varchar(50) by applyContact — same DERIVED rule as email")
                    .hasSize(50)
                    .isEqualTo(("a".repeat(60) + " b").substring(0, 50));
        }
    }

    @Nested
    @DisplayName("M7c — applyAddress: buildUsuprop (4 líneas con '\\n' — legalName + cal1 + line3 + line4)")
    class BuildUsuprop {

        @Test
        @DisplayName("Con PostalCodeProjection → 4 líneas completas: legalName, cal1, 'postalCode city', 'province (country)'")
        void usupropWithProjection() {
            // Spec note: usamos streetName="Real 6" con streetNumber=null
            // para que concatStreet emita cal1="CL Real 6" (sin coma).
            // Si pasáramos number="6" concatStreet insertaría ", " y
            // cal1 sería "CL Real, 6" — comportamiento que ya cubre M7a
            // y que aquí sólo ensuciaría la lectura de la línea 2.
            String usuprop = applyAddressUsuprop(
                    "Acme S.L.", "CL", "Real 6", null, null, null,
                    new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES"));

            assertThat(usuprop)
                    .as("buildUsuprop joins 4 lines with '\\n'; line4 uses the projection's province + country")
                    .isEqualTo("Acme S.L.\nCL Real 6\n15010 A Coruña\nA Coruña (España)");
        }

        @Test
        @DisplayName("Sin PostalCodeProjection → line4 vacío; line3 sigue armado desde la dirección (postalCode + city)")
        void usupropWithoutProjection() {
            // Spec note: la rama `projection == null` sólo vacía line4.
            // line3 sigue siendo `address.postalCode() + " " + address.city()`
            // porque la fuente de la línea 3 es SIEMPRE la dirección
            // (per Q4: "el city que escribió Datom"), no la proyección.
            // La ausencia de proyección sólo se nota en la línea 4
            // (`<province> (<country>)`) que queda vacía.
            // Usamos streetName="Real 6" sin streetNumber para que cal1
            // sea "CL Real 6" sin coma, igual que en el caso con proyección.
            String usuprop = applyAddressUsuprop(
                    "Acme S.L.", "CL", "Real 6", null, null, null, null);

            assertThat(usuprop)
                    .as("without projection: line3 keeps postalCode + city from the address; line4 collapses to ''")
                    .isEqualTo("Acme S.L.\nCL Real 6\n15010 A Coruña\n");
        }
    }

    // --------------------------------------------------------------------
    // M9 — resolveCountryCode: cif + tipivacl2 → CountryCode (alpha-2)
    //
    // Helper package-private que el adapter (WingestCustomerGateway.findByCode)
    // necesita para construir el Country que pasa a ErpPostalCodeGateway.findByFullCode
    // antes de recuperar la PostalCodeProjection. La regla es el inverso exacto
    // de resolveCif: cuando tipivacl2 == 1 (SPAIN) el cif no lleva prefijo
    // (country = "ES"); en otro caso el cif es `code(2) + vat`, y el code
    // se extrae como los primeros 2 caracteres. Si el cif está mal formado
    // (longitud < 2) cae al fallback "ES" para no tirar el read path.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("M9 — resolveCountryCode: cif + tipivacl2 → CountryCode (alpha-2)")
    class ResolveCountryCode {

        @Test
        @DisplayName("tipivacl2 = 1 (SPAIN) → 'ES' (sin prefijo en cif, country fijo)")
        void spainTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000001)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("tipivacl2 = 2 (EU) + cif 'PT123456789' → 'PT' (prefijo alfa-2 extraído)")
        void euTipivacl2_ptCif_mapsToPt() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000002)
                    .withCif("PT123456789")
                    .withTipivacl2(2)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("PT");
        }

        @Test
        @DisplayName("tipivacl2 = 3 (NON_EU) + cif 'IT12345678901' → 'IT'")
        void nonEuTipivacl2_itCif_mapsToIt() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000003)
                    .withCif("IT12345678901")
                    .withTipivacl2(3)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("IT");
        }

        @Test
        @DisplayName("tipivacl2 = 4 (CANARY_ISLANDS) + cif 'B12345678' → 'ES' (Canarias es ES fiscalmente)")
        void canaryIslandsTipivacl2_esCif_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000004)
                    .withCif("B12345678")
                    .withTipivacl2(4)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("tipivacl2 = 4 (Canary Islands) is Spanish fiscal territory — no cif prefix → ES")
                    .isEqualTo("ES");
        }

        @Test
        @DisplayName("tipivacl2 null → 'ES' (fallback SPAIN por defecto)")
        void nullTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000005)
                    .withCif("B12345678")
                    .withTipivacl2(null)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("cif null + tipivacl2 = 2 → 'ES' (fallback cuando el cif no se puede parsear)")
        void nullCif_euTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000006)
                    .withCif(null)
                    .withTipivacl2(2)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("A null cif with non-Spain tipivacl2 must NOT throw — falls back to ES")
                    .isEqualTo("ES");
        }

        @Test
        @DisplayName("cif de 1 char + tipivacl2 = 2 → 'ES' (cif demasiado corto para extraer prefijo)")
        void tooShortCif_euTipivacl2_mapsToEs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000007)
                    .withCif("X")
                    .withTipivacl2(2)
                    .build();

            CountryCode code = CustomerEntityMapper.resolveCountryCode(entity);

            assertThat(code.value())
                    .as("A cif shorter than 2 chars cannot host a country prefix — falls back to ES")
                    .isEqualTo("ES");
        }
    }

    @Nested
    @DisplayName("M8 — resolveGroupCode: inverso de codter (String → GroupCode)")
    class ResolveGroupCode {

        @Test
        @DisplayName("codter null → GroupCode null (standalone cliente)")
        void nullCodterMapsToNull() {
            GroupCode groupCode = CustomerEntityMapper.resolveGroupCode(null);

            assertThat(groupCode)
                    .as("A null codter is the bypass for 'no group' — collapses to a null GroupCode")
                    .isNull();
        }

        @Test
        @DisplayName("codter '' (vacío, DDL default) → GroupCode null")
        void emptyCodterMapsToNull() {
            GroupCode groupCode = CustomerEntityMapper.resolveGroupCode("");

            assertThat(groupCode)
                    .as("The DDL default '' for codter is the standalone-cliente sentinel — collapses to null")
                    .isNull();
        }

        @Test
        @DisplayName("codter '42' → GroupCode(42)")
        void positiveIntegerCodterMapsToGroupCode() {
            GroupCode groupCode = CustomerEntityMapper.resolveGroupCode("42");

            assertThat(groupCode)
                    .as("A non-empty all-digit codter within int range must round-trip into a positive GroupCode")
                    .isNotNull()
                    .extracting(GroupCode::value)
                    .isEqualTo(42);
        }

        @Test
        @DisplayName("codter '0' → GroupCode null (parsed <= 0 fallback)")
        void zeroCodterMapsToNull() {
            GroupCode groupCode = CustomerEntityMapper.resolveGroupCode("0");

            assertThat(groupCode)
                    .as("codter '0' parses cleanly but the GroupCode invariant rejects 0 — collapses to null")
                    .isNull();
        }

        @Test
        @DisplayName("codter 'abc' (no numérico) → GroupCode null (NumberFormatException → fallback)")
        void nonNumericCodterMapsToNull() {
            GroupCode groupCode = CustomerEntityMapper.resolveGroupCode("abc");

            assertThat(groupCode)
                    .as("A non-numeric codter must NOT throw — the helper swallows the NumberFormatException and returns null")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // M10 — resolveTaxInvestment: tipcli = "DIS2" → taxInvestment = true
    //
    // taxInvestment (boolean en el dominio) modela la marca de "inversión
    // de sujeto pasivo" que el régimen fiscal español dispara para
    // distribuidores (DIS / DIS2). La columna Wingest que codifica esto
    // NO está en identification — vive en commercial.tipcli (Region 3
    // "Tipo / Clasificación"), no en cif / tipivacl2 / tipodni. La
    // derivación es por tanto una proyección cross-embeddable:
    // `tipcli.equals("DIS2")` ⇒ `taxInvestment = true`. Cualquier otro
    // tipcli (DIS, PAR, COL, ORG, EMPP, …) ⇒ `false`. La constante
    // TIPCLI_DIS2 vive en CustomerIdentificationMapper (este mapper) y
    // se compara con equals(...) sobre el lado izquierdo para tolerar
    // un eventual tipcli null (defensivo — el DDL es NOT NULL pero la
    // entidad es mutable desde tests).
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("M10 — resolveTaxInvestment: tipcli = \"DIS2\" → taxInvestment = true")
    class ResolveTaxInvestment {

        @Test
        @DisplayName("tipcli = 'DIS2' → taxInvestment = true (DIS distribution + tax investment)")
        void dis2MapsToTrue() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100001)
                    .withTipcli("DIS2")
                    .build();

            assertThat(CustomerEntityMapper.resolveTaxInvestment(entity))
                    .as("tipcli 'DIS2' is the only marker for taxInvestment = true")
                    .isTrue();
        }

        @Test
        @DisplayName("tipcli = 'DIS' (Distribución sin inversión) → taxInvestment = false")
        void disMapsToFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100002)
                    .withTipcli("DIS")
                    .build();

            assertThat(CustomerEntityMapper.resolveTaxInvestment(entity))
                    .as("'DIS' is distribution WITHOUT investment — must collapse to false")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli = 'PAR' (default) → taxInvestment = false")
        void parMapsToFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100003)
                    .withTipcli("PAR")
                    .build();

            assertThat(CustomerEntityMapper.resolveTaxInvestment(entity))
                    .as("Default tipcli 'PAR' (Particulares) has no investment flag")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli vacío '' (DDL default) → taxInvestment = false (boundary)")
        void emptyTipcliMapsToFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100004)
                    .withTipcli("")
                    .build();

            assertThat(CustomerEntityMapper.resolveTaxInvestment(entity))
                    .as("DDL NOT NULL default '' for tipcli must NOT be confused with 'DIS2'")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli null (defensivo) → taxInvestment = false (no NPE)")
        void nullTipcliMapsToFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100005)
                    .withTipcli(null)
                    .build();

            assertThat(CustomerEntityMapper.resolveTaxInvestment(entity))
                    .as("Constant-on-left equals(...) must tolerate null — no NPE, no false positive")
                    .isFalse();
        }
    }

    // --------------------------------------------------------------------
    // toDomain: commercial.tipcli → identification.taxInvestment (wiring)
    //
    // Estos tests cierran el ciclo completo: la columna TIPCLI (que vive
    // en el embeddable `commercial`) proyecta el flag taxInvestment
    // dentro del VO identification que devuelve toDomain. Antes de la
    // corrección, toDomain hardcodeaba `false` en esa posición — el flag
    // estaba sistemáticamente perdido en el read path. Estos tests son la
    // red de seguridad para que esa regresión no vuelva a colarse: si
    // alguien vuelve a cablear `false` en lugar de invocar
    // resolveTaxInvestment(entity), el caso DIS2 falla.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: tipcli → identification.taxInvestment (wiring cross-embeddable)")
    class ToDomainTaxInvestment {

        @Test
        @DisplayName("tipcli = 'DIS2' → identification.taxInvestment = true (ciclo completo)")
        void dis2_propagatesAsTaxInvestmentTrue() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9200001)
                    .withTipcli("DIS2")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().taxInvestment())
                    .as("toDomain must derive the value from commercial.tipcli — DIS2 is the only positive marker")
                    .isTrue();
        }

        @Test
        @DisplayName("tipcli = 'DIS' (sin inversión) → identification.taxInvestment = false")
        void dis_propagatesAsTaxInvestmentFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9200002)
                    .withTipcli("DIS")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().taxInvestment())
                    .as("'DIS' (Distribución without investment) must not be promoted to true")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli = 'PAR' (default) → identification.taxInvestment = false")
        void par_propagatesAsTaxInvestmentFalse() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9200003)
                    .withTipcli("PAR")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().taxInvestment())
                    .isFalse();
        }
    }

    // --------------------------------------------------------------------
    // M11 — resolveVatRegime: regiva (String) → VatRegime (VO)
    //
    // Inverso de apply() para el campo fiscal: el bridge escribe
    // id.vatRegime().code() en la columna REGIVA (o deja el default ""
    // cuando vatRegime es null), y el read path debe reconstruir el
    // VatRegime desde el String persistido. La columna es
    // varchar(3) NOT NULL con default "" — el helper trata "" y null
    // como "sin régimen asignado" (null). Para un código válido de 2
    // chars matching [A-Z0-9]{2}, retorna new VatRegime(regiva) por
    // bypass canonical constructor (read path skips re-validation,
    // ADR-007). Datos malformados (1 char, 3 chars, lowercase) caen a
    // null en lugar de propagar el VO corrupto — mismo patrón
    // defensivo que resolveGroupCode.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("M11 — resolveVatRegime: regiva (String) → VatRegime (VO)")
    class ResolveVatRegime {

        @Test
        @DisplayName("regiva = 'R1' → VatRegime con code = 'R1' (caso típico)")
        void regiva_R1_mapsToVatRegimeR1() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("R1");

            assertThat(vatRegime)
                    .as("Valid 2-char code must round-trip into a VatRegime VO")
                    .isNotNull();
            assertThat(vatRegime.code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("regiva = 'R2' → VatRegime con code = 'R2'")
        void regiva_R2_mapsToVatRegimeR2() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("R2");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("R2");
        }

        @Test
        @DisplayName("regiva = 'AB' (alfabético puro) → VatRegime con code = 'AB'")
        void regiva_alphabetic_mapsToVatRegime() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("AB");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("AB");
        }

        @Test
        @DisplayName("regiva = '01' (numérico puro) → VatRegime con code = '01'")
        void regiva_numeric_mapsToVatRegime() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("01");

            assertThat(vatRegime).isNotNull();
            assertThat(vatRegime.code()).isEqualTo("01");
        }

        @Test
        @DisplayName("regiva '' (DDL default) → null (sin régimen asignado)")
        void emptyRegiva_mapsToNull() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("");

            assertThat(vatRegime)
                    .as("The DDL NOT NULL default '' for regiva means 'no regime' — collapses to null")
                    .isNull();
        }

        @Test
        @DisplayName("regiva null (defensivo) → null")
        void nullRegiva_mapsToNull() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime(null);

            assertThat(vatRegime).isNull();
        }

        @Test
        @DisplayName("regiva = 'R' (1 char, demasiado corto) → null (defensivo, sin throw)")
        void tooShortRegiva_mapsToNull() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("R");

            assertThat(vatRegime)
                    .as("A 1-char regiva violates the [A-Z0-9]{2} invariant — must NOT throw, must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("regiva = 'R12' (3 chars, DDL lo permite, no es [A-Z0-9]{2}) → null (defensivo)")
        void tooLongRegiva_mapsToNull() {
            VatRegime vatRegime = CustomerEntityMapper.resolveVatRegime("R12");

            assertThat(vatRegime)
                    .as("The DDL allows 3 chars but the VatRegime invariant is strictly {2} — must NOT propagate malformed data")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // toDomain: identification.regiva → identification.vatRegime (wiring)
    //
    // Cierra el ciclo read path: la columna REGIVA (que vive en el
    // embeddable `identification`) proyecta al VO vatRegime dentro de
    // identification que devuelve toDomain. Antes de la corrección,
    // toDomain hardcodeaba `null` en esa posición — el régimen fiscal
    // del cliente estaba sistemáticamente perdido en el read path (la
    // rama de tipivacli seguía clasificando por el default "M" sin
    // información de régimen). Estos tests son la red de seguridad:
    // si alguien vuelve a cablear `null` en lugar de invocar
    // resolveVatRegime(regiva), el caso con código no trivial falla.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: regiva → identification.vatRegime (wiring)")
    class ToDomainVatRegime {

        @Test
        @DisplayName("regiva = 'R1' → identification.vatRegime.code() = 'R1' (ciclo completo)")
        void regiva_R1_propagatesAsVatRegimeR1() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9400001)
                    .withRegiva("R1")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().vatRegime())
                    .as("toDomain must reconstruct vatRegime from identification.regiva")
                    .isNotNull();
            assertThat(domain.identification().vatRegime().code()).isEqualTo("R1");
        }

        @Test
        @DisplayName("regiva = 'R2' → identification.vatRegime.code() = 'R2'")
        void regiva_R2_propagatesAsVatRegimeR2() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9400002)
                    .withRegiva("R2")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().vatRegime()).isNotNull();
            assertThat(domain.identification().vatRegime().code()).isEqualTo("R2");
        }

        @Test
        @DisplayName("regiva '' (DDL default) → identification.vatRegime() = null (sin régimen)")
        void emptyRegiva_propagatesAsNull() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9400003)
                    .withRegiva("")
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().vatRegime())
                    .as("regiva '' means 'no regime assigned' — vatRegime must collapse to null")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // M12 — resolveWithholdings: tanirpf (BigDecimal) → WithholdingRate (VO)
    //
    // Inverso de apply() para la retención IRPF. El bridge escribe
    // id.withholdings().value() en TANIRPF (o deja el constructor default
    // BigDecimal.ZERO cuando withholdings es null), y el read path debe
    // reconstruir el VO desde el BigDecimal persistido. La columna es
    // numeric(5,2) NOT NULL con default BigDecimal.ZERO — el helper
    // trata null y ZERO como "sin retención asignada" (null). Para
    // cualquier valor en (0, 100] lo envuelve en el bypass canonical
    // new WithholdingRate(...) (read path skips re-validation, ADR-007).
    // Valores fuera del rango [0, 100] colapsan a null en lugar de
    // propagar un VO corrupto — mismo patrón defensivo que resolveGroupCode
    // y resolveVatRegime.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("M12 — resolveWithholdings: tanirpf (BigDecimal) → WithholdingRate (VO)")
    class ResolveWithholdings {

        @Test
        @DisplayName("tanirpf = '15.00' → WithholdingRate con value = 15.00 (caso típico)")
        void tanirpf_15_mapsToWithholdingRate() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("15.00"));

            assertThat(wr)
                    .as("Valid 2-decimal percentage must round-trip into a WithholdingRate VO")
                    .isNotNull();
            assertThat(wr.value()).isEqualByComparingTo(new BigDecimal("15.00"));
        }

        @Test
        @DisplayName("tanirpf = '19.50' → WithholdingRate con value = 19.50")
        void tanirpf_19_50_mapsToWithholdingRate() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("19.50"));

            assertThat(wr).isNotNull();
            assertThat(wr.value()).isEqualByComparingTo(new BigDecimal("19.50"));
        }

        @Test
        @DisplayName("tanirpf = '100.00' (límite superior) → WithholdingRate con value = 100.00")
        void tanirpf_100_mapsToWithholdingRate() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("100.00"));

            assertThat(wr)
                    .as("100% is the upper boundary of the VO invariant — must pass through")
                    .isNotNull();
            assertThat(wr.value()).isEqualByComparingTo(new BigDecimal("100.00"));
        }

        @Test
        @DisplayName("tanirpf = '0.01' (límite inferior estricto) → WithholdingRate con value = 0.01")
        void tanirpf_0_01_mapsToWithholdingRate() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("0.01"));

            assertThat(wr)
                    .as("Any value strictly greater than ZERO must produce a VO — ZERO is the 'absent' sentinel")
                    .isNotNull();
            assertThat(wr.value()).isEqualByComparingTo(new BigDecimal("0.01"));
        }

        @Test
        @DisplayName("tanirpf = BigDecimal.ZERO (DDL default) → null (sin retención asignada)")
        void zeroTanirpf_mapsToNull() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(BigDecimal.ZERO);

            assertThat(wr)
                    .as("The DDL NOT NULL default ZERO means 'no withholding assigned' — collapses to null")
                    .isNull();
        }

        @Test
        @DisplayName("tanirpf null (defensivo) → null")
        void nullTanirpf_mapsToNull() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(null);

            assertThat(wr).isNull();
        }

        @Test
        @DisplayName("tanirpf = '150.00' (out of range, >100) → null (defensivo, no throw)")
        void aboveMaxTanirpf_mapsToNull() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("150.00"));

            assertThat(wr)
                    .as("numeric(5,2) permits >100 but the VO invariant is [0,100] — must NOT propagate corrupt VO")
                    .isNull();
        }

        @Test
        @DisplayName("tanirpf = '-1.00' (negativo, fuera de rango) → null (defensivo, no throw)")
        void negativeTanirpf_mapsToNull() {
            WithholdingRate wr = CustomerEntityMapper.resolveWithholdings(new BigDecimal("-1.00"));

            assertThat(wr)
                    .as("Negative retention violates the VO invariant — must NOT propagate corrupt VO")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // toDomain: identification.tanirpf → identification.withholdings (wiring)
    //
    // Cierra el ciclo read path: la columna TANIRPF (que vive en el
    // embeddable `identification`) proyecta al VO withholdings dentro de
    // identification que devuelve toDomain. Antes de la corrección,
    // toDomain hardcodeaba `null` en esa posición — la retención IRPF
    // estaba sistemáticamente perdida en el read path. Estos tests son
    // la red de seguridad: si alguien vuelve a cablear `null` en lugar
    // de invocar resolveWithholdings(tanirpf), el caso con valor
    // no-trivial falla.
    // --------------------------------------------------------------------

    @Nested
    @DisplayName("toDomain: tanirpf → identification.withholdings (wiring)")
    class ToDomainWithholdings {

        @Test
        @DisplayName("tanirpf = '15.00' → identification.withholdings.value() = 15.00 (ciclo completo)")
        void tanirpf_15_propagatesAsWithholdingRate() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9500001)
                    .withTanirpf(new BigDecimal("15.00"))
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().withholdings())
                    .as("toDomain must reconstruct withholdings from identification.tanirpf")
                    .isNotNull();
            assertThat(domain.identification().withholdings().value())
                    .isEqualByComparingTo(new BigDecimal("15.00"));
        }

        @Test
        @DisplayName("tanirpf = '19.50' → identification.withholdings.value() = 19.50")
        void tanirpf_19_50_propagatesAsWithholdingRate() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9500002)
                    .withTanirpf(new BigDecimal("19.50"))
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().withholdings()).isNotNull();
            assertThat(domain.identification().withholdings().value())
                    .isEqualByComparingTo(new BigDecimal("19.50"));
        }

        @Test
        @DisplayName("tanirpf = BigDecimal.ZERO (DDL default) → identification.withholdings() = null")
        void zeroTanirpf_propagatesAsNull() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9500003)
                    .withTanirpf(BigDecimal.ZERO)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity, null);

            assertThat(domain.identification().withholdings())
                    .as("tanirpf ZERO means 'no withholding assigned' — withholdings must be null")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Customer builder for the toEntity-level tests above. Mirrors the
    // shape of `CustomerMother` but is local to this file so the mapper
    // tests stay self-contained and avoid pulling cross-class state.
    // --------------------------------------------------------------------

    private static final class CustomerBuilder {

        private String legalName = "EMPRESA TEST S.L.";
        private String tradeName = "EMPRESA TEST";
        private String email = "user@example.com";
        private String contactLastName = "Pérez";
        private String city = "A Coruña";
        private BillingType billingType = BillingType.MONTHLY;
        private ResidenceType residenceType = ResidenceType.SPAIN;
        private VatRegime vatRegime = VatRegime.of("R1");
        private com.digalco.erp.customer.domain.valueobjects.GroupCode groupCode;
        private IdentificationType identificationType = IdentificationType.NIF_CIF_NIE;
        private Integer intervalDays = null;
        private Integer numberOfPayments = null;
        private com.digalco.erp.customer.domain.valueobjects.Currency currency =
                com.digalco.erp.customer.domain.valueobjects.Currency.EUR;

        CustomerBuilder withLegalName(String legalName) {
            this.legalName = legalName;
            return this;
        }

        CustomerBuilder withTradeName(String tradeName) {
            this.tradeName = tradeName;
            return this;
        }

        CustomerBuilder withEmail(String email) {
            this.email = email;
            return this;
        }

        CustomerBuilder withContactLastName(String last) {
            this.contactLastName = last;
            return this;
        }

        CustomerBuilder withCity(String city) {
            this.city = city;
            return this;
        }

        CustomerBuilder withBillingType(BillingType billingType) {
            this.billingType = billingType;
            return this;
        }

        CustomerBuilder withResidenceType(ResidenceType residenceType) {
            this.residenceType = residenceType;
            return this;
        }

        CustomerBuilder withVatRegime(VatRegime vatRegime) {
            this.vatRegime = vatRegime;
            return this;
        }

        CustomerBuilder withGroupCode(com.digalco.erp.customer.domain.valueobjects.GroupCode groupCode) {
            this.groupCode = groupCode;
            return this;
        }

        CustomerBuilder withIdentificationType(IdentificationType identificationType) {
            this.identificationType = identificationType;
            return this;
        }

        CustomerBuilder withIntervalDays(Integer intervalDays) {
            this.intervalDays = intervalDays;
            return this;
        }

        CustomerBuilder withNumberOfPayments(Integer numberOfPayments) {
            this.numberOfPayments = numberOfPayments;
            return this;
        }

        CustomerBuilder withCurrency(com.digalco.erp.customer.domain.valueobjects.Currency currency) {
            this.currency = currency;
            return this;
        }

        Customer build() {
            Country es = Country.create("ES", "España");
            CustomerIdentification identification = new CustomerIdentification(
                    Code.create(1001),
                    es,
                    residenceType,
                    VatNumber.create(es.code(), "B12345678"),
                    identificationType,
                    PersonType.LEGAL,
                    vatRegime,
                    WithholdingRate.of(new BigDecimal("15.00")),
                    false,
                    new LegalName(legalName),
                    new TradeName(tradeName),
                    Activity.of(List.of("EMPP")),
                    groupCode);
            CustomerCommercial commercial = CustomerCommercial.create(
                    billingType,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    currency);
            CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                    PaymentMethodName.create("Recibo 30 días"),
                    PaymentDays.of(List.of(15, 30)),
                    intervalDays == null ? null : PaymentIntervalDays.create(intervalDays),
                    numberOfPayments == null ? null : NumberOfPayments.create(numberOfPayments));
            CustomerAddress billingAddress = CustomerAddress.create(
                    "CL", "Calle Real", "6", null, null,
                    city, "15010", "A Coruña", "ES", "España");
            CustomerContact contact = CustomerContact.create(
                    PhoneNumber.create("+34", "981123456"),
                    new Email(email),
                    ContactPersonFirstName.create("Juan"),
                    new ContactPersonLastName(contactLastName));

            return Customer.create(
                    identification, commercial, paymentMethod,
                    billingAddress, contact, defaultRegistrationDate(), null, true);
        }

        
        private com.digalco.erp.customer.domain.valueobjects.RegistrationDate defaultRegistrationDate() {
            return com.digalco.erp.customer.domain.valueobjects.RegistrationDate.of(
                    DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30)));
        }
    }

    private static CustomerBuilder aCustomer() {
        return new CustomerBuilder();
    }

    private static PostalCodeProjection postalProjection() {
        return new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    }

    // --------------------------------------------------------------------
    // Helpers (existing — preserve untouched below)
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
        Country es = Country.create("ES", "España");
        return CustomerIdentification.create(
                Code.create(1001),
                es,
                ResidenceType.SPAIN,
                VatNumber.create(es.code(), "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                regime,
                WithholdingRate.of(new java.math.BigDecimal("15.00")),
                taxInvestment,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(activities),
                null);
    }

    
    private static CustomerIdentification identificationWithCountry(Country country,
                                                                  ResidenceType residenceType,
                                                                  String vatValue) {
        return CustomerIdentification.create(
                Code.create(1001),
                country,
                residenceType,
                VatNumber.create(country.code(), vatValue),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new java.math.BigDecimal("15.00")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(List.of("EMPP")),
                null);
    }

    // --------------------------------------------------------------------
    // Bloque 1 — helpers para los huecos de cobertura (M5..M8)
    //
    // Cada helper encapsula la construcción del VO de entrada y la
    // invocación del seam package-private (applyCommercial / applyAddress /
    // applyContact) que ejercita el helper privado (mapAgent / resolveTippor /
    // concatStreet / concatContactName / buildUsuprop). El helper devuelve
    // la entidad (o el campo concreto que el test quiere leer) para que el
    // aserto del @Nested quede aislado y legible.
    // --------------------------------------------------------------------

    
    private static CustomerEntity applyCommercialWithAgent(String agentName) {
        AgentName agent = agentName == null ? null : AgentName.create(agentName);
        CustomerCommercial commercial = CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                agent,
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                com.digalco.erp.customer.domain.valueobjects.Currency.EUR);
        CustomerEntity entity = new CustomerEntity();
        CustomerEntityMapper.applyCommercial(
                entity, commercial, aCustomer().build().identification());
        return entity;
    }

    
    private static CustomerEntity applyCommercialWithTippor(TransportType transportType,
                                                            ShippingServiceName shippingService) {
        CustomerCommercial commercial = CustomerCommercial.create(
                BillingType.MONTHLY,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                transportType,
                shippingService,
                com.digalco.erp.customer.domain.valueobjects.Currency.EUR);
        CustomerEntity entity = new CustomerEntity();
        CustomerEntityMapper.applyCommercial(
                entity, commercial, aCustomer().build().identification());
        return entity;
    }

    
    private static String applyAddressCal1(String type,
                                           String name,
                                           String number,
                                           String floor,
                                           String apartment) {
        CustomerAddress address = CustomerAddress.create(
                type, name, number, floor, apartment,
                "A Coruña", "15010", "A Coruña", "ES", "España");
        CustomerEntity entity = new CustomerEntity();
        CustomerEntityMapper.applyAddress(
                entity, address, postalProjection(), aCustomer().build().identification());
        return entity.getAddress().getCal1();
    }

    
    private static String applyContactPercon(String first, String last) {
        CustomerContact contact = CustomerContact.create(
                PhoneNumber.create("+34", "981123456"),
                new Email("user@example.com"),
                ContactPersonFirstName.create(first),
                new ContactPersonLastName(last));
        CustomerEntity entity = new CustomerEntity();
        CustomerEntityMapper.applyContact(entity, contact);
        return entity.getContact().getPercon();
    }

    
    private static String applyAddressUsuprop(String legalName,
                                               String type,
                                               String name,
                                               String number,
                                               String floor,
                                               String apartment,
                                               PostalCodeProjection projection) {
        Customer input = aCustomer().withLegalName(legalName).build();
        CustomerAddress address = CustomerAddress.create(
                type, name, number, floor, apartment,
                "A Coruña", "15010", "A Coruña", "ES", "España");
        CustomerEntity entity = new CustomerEntity();
        CustomerEntityMapper.applyAddress(
                entity, address, projection, input.identification());
        return entity.getAddress().getUsuprop();
    }
}
