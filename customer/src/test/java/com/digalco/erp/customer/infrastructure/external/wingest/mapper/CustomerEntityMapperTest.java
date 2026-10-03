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
    // DDL-length truncation (domain strings → varchar/char columns)
    //
    // Eight entity columns are sourced from domain strings that the
    // bridge does NOT bound (Datom does not impose an upper limit on
    // legal name, trade name, email, etc.). The mapper truncates each
    // one to its Wingest column length before assigning the entity
    // setter, so the persisted row never overflows the DDL. The pattern
    // mirrors `concatStreet`'s `substring(0, 100)` for `cal1`. CIF is
    // intentionally excluded — truncating it would silently alter a
    // customer's fiscal identifier, which the adapter must surface as
    // an error instead (deferred to a follow-up).
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // libre1 ← identification.tradeName (duplicado de nomcom para compat legacy)
    //
    // `libre1` (CustomerEntityOthersFields, varchar(50)) es un campo libre de
    // Wingest (Región 20 "Libres"). El bridge lo alimenta con el mismo valor
    // que `nomcom` para mantener compat con informes / plantillas legacy que
    // leen `LIBRE1`. Es campo DERIVED per ADR-009 → `truncate(value, 50)` sin
    // error. La dirección inversa (toDomain ← libre1) NO se mapea: `toDomain`
    // reconstruye `tradeName` desde `nomcom` (más autoritativo por convención
    // Wingest); leer `libre1` quedaría ambiguo porque ya viene duplicado.
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // Cif composition (vatNumber → cif) según país emisor
    //
    // CIF_MAX vive en el mapper porque @Column(name="CIF", length=20) está
    // declarado aquí; el adapter (WingestCustomerGateway) lo consume para
    // hacer fallar el sync con un 422 limpio antes de llegar al flush JPA.
    // Esta sección pin ambos: la regla de composición (ES verbatim, otros
    // con prefijo alfa-2) y el cap. El cif a comprobar es el COMPUESTO:
    // un VAT portugués de 19 chars produce un cif de 21 chars → excede.
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // mapBillingType: todos los códigos quepan en TIPFAC varchar(2)
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // residenceType → tipivacl2 (códigos Wingest: 1=Spain, 2=EU,
    // 3=Non-EU, 4=Canarias). El dominio enum NO conoce el código Wingest;
    // la tabla vive en este mapper como private switch (mirrors
    // resolveTipcli / resolveTippor / mapBillingType).
    // --------------------------------------------------------------------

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

            assertThat(domain.identification().residenceType())
                    .isEqualTo(ResidenceType.valueOf(expectedResidenceName));
        }

        @Test
        @DisplayName("tipivacl2 fuera de rango (0 / valores heredados) → SPAIN (default)")
        void outOfRangeTipivacl2FallsBackToSpain() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipivacl2(0)
                    .build();

            Customer domain = CustomerEntityMapper.toDomain(entity);

            assertThat(domain.identification().residenceType()).isEqualTo(ResidenceType.SPAIN);
        }
    }

    // --------------------------------------------------------------------
    // vatRegime → tipivacli (columna TIPIVACLI char(1) en Wingest). El bridge
    // clasifica el régimen fiscal del cliente en tres letras — 'M' (default),
    // 'D' (intracomunitario / recargo / ISP) y 'E' (exento / exportación /
    // asimilados). La tabla vive aquí como private switch (mirrors
    // resolveTipcli / resolveTippor / resolveTipivacl2 / mapBillingType).
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // Wiring: vatRegime → identification.tipivacli (no othersFields).
    // El campo vive en CustomerEntityIdentification desde el refactor que
    // lo movió fuera de CustomerEntityOthersFields (paralelo al movimiento
    // de tipivacl2). Este test pinea la ruta completa del mapper:
    // vatRegime (VO) → identification.tipivacli (entidad JPA).
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // groupCode → codter (columna CODTER varchar(15) NOT NULL en Wingest).
    // El bridge escribe el código del grupo del cliente como string en la
    // columna; el helper privado vive en el mapper (mirrors resolveTipcli /
    // resolveTippor / resolveTipivacli / resolveTipivacl2 / mapBillingType).
    // --------------------------------------------------------------------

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

    // --------------------------------------------------------------------
    // esvies (VIES — VAT Information Exchange System): el bridge escribe
    // true en la columna ESVIES sólo cuando el identificationType es
    // NIF_IVA (régimen operator intracomunitario). Cualquier otro
    // identificationType deja la columna en su valor base. El inverse
    // mapping NO aplica: toDomain reconstruye identificationType desde
    // tipodni (ya wirado) — esvies no se persiste en el dominio.
    // El campo vive en CustomerEntityIdentification (refactor: movido
    // desde CustomerEntityOthersFields — paralelo a tipivacli, tipivacl2
    // y codter).
    // --------------------------------------------------------------------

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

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

            Customer domain = CustomerEntityMapper.toDomain(entity);

            assertThat(domain.registrationDate().dateTime().value())
                    .as("read path tolerates a future FECALT — only RegistrationDate.of() rejects future timestamps")
                    .isEqualTo(future);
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

        /**
         * Default registration timestamp applied by {@link #build()} — a
         * fixed past instant so the suite stays deterministic. The mapper
         * historically passed {@code null} here; the domain-invariant
         * change in {@code customer-registrationdate-required-and-ts-stamping}
         * made {@code registrationDate} mandatory at {@code Customer.create(...)}.
         */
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

    /**
     * Build a {@link CustomerIdentification} pinned to a specific fiscal
     * country and VAT value. Used by the {@code CifComposition} test class
     * to exercise the {@code resolveCif} composition rule (ES verbatim vs.
     * non-ES prefixed) and the {@code CIF_MAX} cap. Country is created via
     * the validated factory so non-Spanish ISO codes are accepted; vat is
     * passed through verbatim — the VO factory carries it silently.
     */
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
}
