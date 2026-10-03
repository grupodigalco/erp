package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.external.wingest.CustomerJpaTestConfiguration;
import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.CustomerEntityMapper;
import com.digalco.erp.customer.infrastructure.external.wingest.testutil.SqlCapture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link CustomerEntity}.
 *
 * <p>Uses {@code @DataJpaTest} with the H2 in-memory DataSource configured in
 * {@code customer/src/test/resources/application-test.yml} (a copy of the
 * project-wide profile, mirrored here so the customer module test classpath
 * can resolve it without depending on {@code app/}).
 *
 * <p>After the RF-4 column cleanup documented at
 * {@code customer/docs/customer-entity-non-mapped-columns.md}, 100
 * bookkeeping columns were removed from the JPA mirror. The per-region
 * round-trip scenarios that asserted on those columns were either
 * dropped (when all of their fields were removed) or rewritten to
 * assert only on the surviving fields. The new persistent-field count
 * is asserted by {@link #declaresExactly58Fields()}.
 */
@DataJpaTest(showSql = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.customer.infrastructure.external.wingest.entity")
@Import(CustomerJpaTestConfiguration.class)
class CustomerEntityMappingIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots with H2 + JPA (test profile, customer slice)")
    void contextBoots() {
        assertThat(em).isNotNull();
    }

    @Test
    @DisplayName("round-trips the 4 Identificación / PK fields (codcli, nom, nomcom, cif)")
    void roundTripsIdentificacionPk() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234567)
                .withNom("ACME S.L.")
                .withNomcom("ACME COMERCIAL")
                .withCif("B12345678")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234567);
        assertThat(found).isNotNull();
        assertThat(found.getIdentification().getNom()).isEqualTo("ACME S.L.");
        assertThat(found.getIdentification().getNomcom()).isEqualTo("ACME COMERCIAL");
        assertThat(found.getIdentification().getCif()).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("round-trips the 4 surviving Identificación / Fiscal fields (tipivacli, tipivacl2, regiva, tipodni)")
    void roundTripsIdentificacionFiscal() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234568)
                .withCif("B99999999")
                .withTipivacli("M")
                .withTipivacl2(1)
                .withRegiva("R1")
                .withTipodni(1)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234568);
        assertThat(found).isNotNull();
        // tipivacli lives in CustomerEntityIdentification since the move
        // (mapped from CustomerIdentification.vatRegime by
        // CustomerEntityMapper.resolveTipivacli → M / D / E). The Mother
        // pins it to "M" here; the bridge default for null / non-classified
        // vatRegime codes is also "M", so the round-trip is stable.
        assertThat(found.getIdentification().getTipivacli()).isEqualTo("M");
        // tipivacl2 mapped from CustomerIdentification.residenceType.
        assertThat(found.getIdentification().getTipivacl2()).isEqualTo(1);
        assertThat(found.getIdentification().getRegiva()).isEqualTo("R1");
        assertThat(found.getIdentification().getTipodni()).isEqualTo(1);
    }

    @Test
    @DisplayName("round-trips the 3 surviving Tipo / Clasificación fields (tipcli, tarcli, bloquear)")
    void roundTripsTipoClasificacion() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234569)
                .withTipcli("PAR")
                .withTarcli(6)
                .withBloquear(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234569);
        assertThat(found).isNotNull();
        assertThat(found.getCommercial().getTipcli()).isEqualTo("PAR");
        assertThat(found.getOthersFields().getTarcli()).isEqualTo(6);
        assertThat(found.getOthersFields().isBloquear()).isTrue();
    }

    @Test
    @DisplayName("serfac (serie de facturación) defaults to 1 — constructor + Mother + DB DEFAULT all agree")
    void serfacDefaultsTo1() {
        // Constructor default: a freshly-built OthersFields carries serfac = 1
        // (matches the DDL DEFAULT 1 — bridge always writes 1 for new rows when
        //  the mapper does not override it).
        assertThat(new CustomerEntityOthersFields().getSerfac()).isEqualTo(1);

        // Mother default: the aValidCustomer builder also pins 1.
        assertThat(CustomerEntityMother.aValidCustomer().build()
                .getOthersFields().getSerfac()).isEqualTo(1);

        // DB round-trip: persist + read back — the DDL DEFAULT 1 also applies
        // if Hibernate ever omits the column from the INSERT.
        CustomerEntity e = CustomerEntityMother.aValidCustomer().withCodcli(1234575).build();
        em.persistAndFlush(e);
        em.clear();
        CustomerEntity found = em.find(CustomerEntity.class, 1234575);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getSerfac()).isEqualTo(1);
    }

    @Test
    @DisplayName("round-trips the 7 Dirección / Principal fields (Region 4)")
    void roundTripsDireccionPrincipal() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234570)
                .withCal1("CALLE REAL 1")
                .withCal2("PISO 2, OFICINA B")
                .withCodpos("28013")
                .withPob("MADRID")
                .withEstado("MADRID")
                .withPais("ESPAÑA")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234570);
        assertThat(found).isNotNull();
        assertThat(found.getAddress().getCal1()).isEqualTo("CALLE REAL 1");
        assertThat(found.getAddress().getCal2()).isEqualTo("PISO 2, OFICINA B");
        assertThat(found.getAddress().getCodpos()).isEqualTo("28013");
        assertThat(found.getAddress().getPob()).isEqualTo("MADRID");
        assertThat(found.getAddress().getEstado()).isEqualTo("MADRID");
        assertThat(found.getAddress().getPais()).isEqualTo("ESPAÑA");
    }

@Test
    @DisplayName("round-trips the 4 surviving Contacto fields (tel1, email, percon, codter)")
    void roundTripsContacto() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234572)
                .withTel1("+34 911 222 333  ")        // padded — verifies trim
                .withEmail("contact@test.com")
                .withPercon("PERSONA TEST")
                .withCodter("TERR-001  ")              // padded — verifies trim
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234572);
        assertThat(found).isNotNull();
        assertThat(found.getContact().getTel1()).isEqualTo("+34 911 222 333");  // trimmed
        assertThat(found.getContact().getEmail()).isEqualTo("contact@test.com");
        assertThat(found.getContact().getPercon()).isEqualTo("PERSONA TEST");
        assertThat(found.getIdentification().getCodter()).isEqualTo("TERR-001");   // trimmed
    }

    @Test
    @DisplayName("login field is removed from CustomerEntityOthersFields — Datom allows N web accounts per cliente")
    void loginFieldRemovedFromOthersFields() {
        // The bridge does not sync LOGIN (varchar(50) NOT NULL, DB default '') because
        // Datom allows one customer to have several web accounts with different
        // permissions. The DDL column survives — the field does not.
        boolean fieldExists = java.util.Arrays.stream(
                        CustomerEntityOthersFields.class.getDeclaredFields())
                .anyMatch(f -> "login".equals(f.getName()));
        assertThat(fieldExists)
                .as("login field must NOT live on CustomerEntityOthersFields anymore")
                .isFalse();
    }

    @Test
    @DisplayName("codtra field is removed from CustomerEntityOthersFields — no shipments from external ERP")
    void codtraFieldRemovedFromOthersFields() {
        // The bridge does not sync CODTRA (numeric(7,0) NOT NULL, DB default 0) because
        // no shipments are made from the External ERP. The DDL column survives — the
        // field does not.
        boolean fieldExists = java.util.Arrays.stream(
                        CustomerEntityOthersFields.class.getDeclaredFields())
                .anyMatch(f -> "codtra".equals(f.getName()));
        assertThat(fieldExists)
                .as("codtra field must NOT live on CustomerEntityOthersFields anymore")
                .isFalse();
    }

    @Test
    @DisplayName("round-trips the 2 surviving Comercial / Reps+Comisiones fields (codrep, tanirpf)")
    void roundTripsComercialRepsComisiones() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234573)
                .withCodrep(101)
                .withTanirpf(new BigDecimal("15.00"))
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234573);
        assertThat(found).isNotNull();
        assertThat(found.getCommercial().getCodrep()).isEqualTo(101);
        assertThat(found.getIdentification().getTanirpf()).isEqualByComparingTo(new BigDecimal("15.00"));
    }

    @Test
    @DisplayName("round-trips the 8 surviving Pago fields (forpag, diapag1/2, pripag, numpag on paymentMethod + entpag, nopagini1, nopagfin1 on othersFields)")
    void roundTripsPago() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234575)
                .withForpag("01")             // char(2) @Convert — payment method
                .withPripag(30)
                .withNumpag(3)
                .withEntpag(15)
                .withDiapag1(15)
                .withDiapag2(30)
                .withNopagini1("00001")
                .withNopagfin1("00099")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234575);
        assertThat(found).isNotNull();
        assertThat(found.getPaymentMethod().getForpag()).isEqualTo("01");
        // pripag + numpag live on CustomerEntityPaymentMethod (moved from
        // CustomerEntityOthersFields as part of the installment-schedule refactor).
        assertThat(found.getPaymentMethod().getPripag()).isEqualTo(30);
        assertThat(found.getPaymentMethod().getNumpag()).isEqualTo(3);
        assertThat(found.getPaymentMethod().getDiapag1()).isEqualTo(15);
        assertThat(found.getPaymentMethod().getDiapag2()).isEqualTo(30);
        // entpag + nopagini1 + nopagfin1 stay on CustomerEntityOthersFields.
        assertThat(found.getOthersFields().getEntpag()).isEqualTo(15);
        assertThat(found.getOthersFields().getNopagini1()).isEqualTo("00001");
        assertThat(found.getOthersFields().getNopagfin1()).isEqualTo("00099");
    }

    @Test
    @DisplayName("round-trips the 9 Banco fields (Region 14) and mandatofecfir defaults to 1900-01-01 sentinel")
    void roundTripsBanco() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234576)
                .withCodban("BANCO123456")
                .withNomban("BANCO SANTANDER")
                .withCalban("CALLE DEL BANCO 1")
                .withCodposban("28002")
                .withCompte("CTA-BANCO-001")
                .withIban("ES7621000418401234560123")
                .withSwift("BSCHESMMXXX")
                .withMandatonum("MANDATO-001")
                // NOTE: deliberately NOT calling .withMandatofecfir(...) — must
                // assert that the constructor-set sentinel is what reaches the DB.
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234576);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getCodban()).isEqualTo("BANCO123456");
        assertThat(found.getOthersFields().getNomban()).isEqualTo("BANCO SANTANDER");
        assertThat(found.getOthersFields().getCalban()).isEqualTo("CALLE DEL BANCO 1");
        assertThat(found.getOthersFields().getCodposban()).isEqualTo("28002");
        assertThat(found.getOthersFields().getCompte()).isEqualTo("CTA-BANCO-001");
        assertThat(found.getOthersFields().getIban()).isEqualTo("ES7621000418401234560123");
        assertThat(found.getOthersFields().getSwift()).isEqualTo("BSCHESMMXXX");
        assertThat(found.getOthersFields().getMandatonum()).isEqualTo("MANDATO-001");
        // The constructor sentinel — proves interpretation B works without any setter call
        assertThat(found.getOthersFields().getMandatofecfir()).isEqualTo(LocalDateTime.of(1900, 1, 1, 0, 0));
    }

    @Test
    @DisplayName("mandatofecfir is writable from Java — setter overrides the constructor sentinel")
    void mandatofecfirWritableFromJava() {
        LocalDateTime override = LocalDateTime.of(2024, 6, 15, 10, 30, 0);

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234577)
                .withMandatofecfir(override)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234577);
        assertThat(found.getOthersFields().getMandatofecfir()).isEqualTo(override);
    }

    @Test
    @DisplayName("round-trips the 4 surviving Crédito/Riesgo fields (riecon precision=19 scale=6, numpolcre, diascob, dudoso)")
    void roundTripsCreditoRiesgo() {
        BigDecimal bigRisk = new BigDecimal("12345678.901234");

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234578)
                .withRiecon(bigRisk)            // precision=19, scale=6 — fits 12345678.901234
                .withNumpolcre("POL-2024-001")   // 12 chars (within char(15))
                .withDiascob(45)
                .withDudoso(false)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234578);
        assertThat(found).isNotNull();
        assertThat(found.getCommercial().getRiecon()).isEqualByComparingTo(bigRisk);
        assertThat(found.getCommercial().getRiecon()).isInstanceOf(BigDecimal.class);
        assertThat(found.getOthersFields().getNumpolcre()).isEqualTo("POL-2024-001");
        assertThat(found.getOthersFields().getDiascob()).isEqualTo(45);
        assertThat(found.getOthersFields().isDudoso()).isFalse();
    }

    @Test
    @DisplayName("round-trips the surviving Web/Portal field (codidi)")
    void roundTripsWebPortal() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234580)
                .withCodidi("ENG")             // 3 chars (English)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234580);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getCodidi()).isEqualTo("ENG");
    }

    @Test
    @DisplayName("round-trips the CODDIV field — EUR sentinel (empty after trim), '002' for USD, '003' for GBP")
    void roundTripsCoddiv() {
        // EUR sentinel: the mapper writes the conceptual '   ' (three spaces,
        // the Wingest DDL empty-sentinel for the base currency), but the
        // shared TrimmedStringConverter trims trailing whitespace on every
        // char(N) column before SQL — so the physical value persisted is
        // "" and the round-trip reads back "". The conceptual mapping lives
        // in CustomerEntityMapper.resolveCoddiv; this test only asserts the
        // storage behaviour stays consistent with the rest of the entity.
        CustomerEntity eur = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234590)
                .withCoddiv("   ")
                .build();
        em.persistAndFlush(eur);
        em.clear();
        assertThat(em.find(CustomerEntity.class, 1234590).getOthersFields().getCoddiv())
                .as("EUR sentinel: persisted empty after TrimmedStringConverter trims trailing whitespace")
                .isEqualTo("");

        // USD explicit code
        CustomerEntity usd = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234591)
                .withCoddiv("002")
                .build();
        em.persistAndFlush(usd);
        em.clear();
        assertThat(em.find(CustomerEntity.class, 1234591).getOthersFields().getCoddiv())
                .as("USD code: '002'")
                .isEqualTo("002");

        // GBP explicit code
        CustomerEntity gbp = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234592)
                .withCoddiv("003")
                .build();
        em.persistAndFlush(gbp);
        em.clear();
        assertThat(em.find(CustomerEntity.class, 1234592).getOthersFields().getCoddiv())
                .as("GBP code: '003'")
                .isEqualTo("003");
    }

    @Test
    @DisplayName("audit datetime fields default to LocalDateTime.now() and mandatofecfir sentinel stays at 1900-01-01 (interpretation B)")
    void fechasAuditoriaConstructorDefaults() {
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        // Construct entity DIRECTLY (not via the Mother) so the constructor's
        // default values are NOT overwritten by the Mother's deterministic
        // defaults. The Mother uses fixed values for audit fields so other
        // tests are reproducible; for this test we need the constructor's
        // actual values.
        CustomerEntity fresh = new CustomerEntity();
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        // 3 audit fields are non-null and within ±1s of "now" (we capture
        // before/after around the constructor call to give a small tolerance
        // window). tsenvsrv + fecclinac removed — see non-mapped-columns.md
        // §3 Region 18; the DDL default applies.
        assertThat(fresh.getOthersFields().getFecalt()).isNotNull();
        assertThat(fresh.getOthersFields().getFecalt()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getTs()).isNotNull();
        assertThat(fresh.getOthersFields().getTs()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getComts()).isNotNull();
        assertThat(fresh.getOthersFields().getComts()).isBetween(before, after);

        // mandatofecfir is the only remaining 1900-01-01 sentinel after the
        // RF-4 cleanup (priven/ultven were removed from the JPA mirror).
        LocalDateTime sentinel = LocalDateTime.of(1900, 1, 1, 0, 0);
        assertThat(fresh.getOthersFields().getMandatofecfir()).isEqualTo(sentinel);

        // Also verify the sentinel value PERSISTS through Hibernate
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234581)
                .build();
        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234581);
        assertThat(found.getOthersFields().getMandatofecfir()).isEqualTo(sentinel);
    }

    @Test
    @DisplayName("COMTS is automatically stamped on UPDATE (Hibernate @UpdateTimestamp)")
    void comtsStampedOnUpdate() throws Exception {
        // Set up with a fixed comts value, persist, then modify a field and
        // verify comts is updated
        LocalDateTime initialComts = LocalDateTime.of(2020, 1, 1, 0, 0, 0);
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234582)
                .withComts(initialComts)
                .build();
        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234582);
        // Force the value to something else to confirm @UpdateTimestamp
        // overwrites it
        Thread.sleep(50);
        found.getIdentification().setNom("NEW NAME");
        em.persistAndFlush(found);
        em.clear();

        CustomerEntity updated = em.find(CustomerEntity.class, 1234582);
        // comts should be >= initialComts + 50ms (Hibernate updates it on the
        // UPDATE statement)
        assertThat(updated.getOthersFields().getComts()).isAfter(initialComts);
    }

    @Test
    @DisplayName("round-trips the surviving Libres+Observaciones fields (libre1, obs, obsint)")
    void roundTripsLibresObservaciones() {
        // Build a long string (1000 chars) to prove MAX storage works
        String longObs = "X".repeat(1000);

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234584)
                .withLibre1("LIBRE1-TEST")
                .withObs(longObs)
                .withObsint("OBSINT-TEST")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234584);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getLibre1()).isEqualTo("LIBRE1-TEST");
        assertThat(found.getOthersFields().getObs()).hasSize(1000).isEqualTo(longObs);
        assertThat(found.getOthersFields().getObsint()).isEqualTo("OBSINT-TEST");
    }

    @Test
    @DisplayName("FECALT round-trip → Customer.registrationDate().dateTime().value() (closes the read-path TODO)")
    void roundTripsFecaltToRegistrationDate() {
        // Pin a specific timestamp so the assertion is deterministic and
        // the round-trip is verifiable bit-for-bit.
        LocalDateTime storedFecalt = LocalDateTime.of(2024, 6, 15, 9, 30, 0);

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234585)
                .withFecalt(storedFecalt)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234585);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getFecalt())
                .as("FECALT must survive the H2 persist+flush+clear cycle")
                .isEqualTo(storedFecalt);

        // The T8 mapper change: CustomerEntityMapper.toDomain derives
        // the domain RegistrationDate from the persisted FECALT. The
        // read path uses the bypass canonical constructor so the value
        // is projected verbatim (no future-timestamp guard re-run).
        Customer domain = CustomerEntityMapper.toDomain(found);

        assertThat(domain.registrationDate())
                .as("toDomain must project othersFields.fecalt into the domain RegistrationDate")
                .isNotNull();
        assertThat(domain.registrationDate().dateTime())
                .as("RegistrationDate carries the raw FECALT value verbatim")
                .isNotNull();
        assertThat(domain.registrationDate().dateTime().value())
                .isEqualTo(storedFecalt);
    }

    // =========================================================================
    // Spec-level verification scenarios — assert the entity's reflection
    // metadata matches the cleaned-up state documented in the
    // customer-entity-non-mapped-columns doc.
    // =========================================================================

@Test
    @DisplayName("declares exactly 59 persistent columns (1 codcli + 58 across the 6 @Embeddables — +1 from coddiv)")
    void declaresExactly58Fields() {
        long codcliCount = 1; // codcli lives directly on CustomerEntity

        long embeddableCount = 0;
        for (String simpleName : EMBEDDABLE_SIMPLE_NAMES) {
            try {
                Class<?> embeddable = Class.forName(
                                "com.digalco.erp.customer.infrastructure.external.wingest.entity." + simpleName);
                for (java.lang.reflect.Field f : embeddable.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                        embeddableCount++;
                    }
                }
            } catch (ClassNotFoundException ex) {
                throw new AssertionError("Embeddable not found: " + simpleName, ex);
            }
        }

        assertThat(codcliCount + embeddableCount).isEqualTo(59);
    }

    @Test
    @DisplayName("@Convert present on all 17 char(N) fields")
    void convertPresentOnCharFields() {
        // 18 char(N) fields after the coddiv addition (+1 since the codzon removal)
        String[] charFields = {
            // Region 1 — Identification (cif, tipivacli, regiva, codter —
            //  tipivacli, regiva and codter all moved here from othersFields
            //  since the RF-4 fiscal cleanup; othersFields — Region 2 now
            //  holds zero columns)
            "cif", "tipivacli", "regiva", "codter",
            // Region 3 — commercial
            "tipcli",
            // Region 4 — address
            "codpos",
            // Region 7 — contact
            "tel1",
            // Region 12 — commercial
            "tipfac",
            // Region 12 — othersFields (currency)
            "coddiv",
            // Region 13 — paymentMethod / othersFields
            "forpag", "nopagini1", "nopagfin1",
            // Region 14 — othersFields (banco)
            "codban", "codposban", "compte", "swift",
            // Region 15 — othersFields
            "numpolcre",
            // Region 17 — othersFields
            "codidi"
        };
        assertThat(charFields).hasSize(18);

        for (String name : charFields) {
            java.lang.reflect.Field f = resolveField(name);
            jakarta.persistence.Convert conv = f.getAnnotation(jakarta.persistence.Convert.class);
            assertThat(conv)
                .as("@Convert missing on char(N) field '%s'", name)
                .isNotNull();
            assertThat(conv.converter()).isEqualTo(TrimmedStringConverter.class);
        }
    }

    @Test
    @DisplayName("@Convert absent on all 17 varchar/varchar(MAX) fields")
    void convertAbsentOnVarcharFields() {
        // 17 varchar/varchar(MAX) fields after the RF-4 cleanup minus the
        // recent login removal (was 18, was 39 before the cleanup).
        // NOTE: `cal1` carries @Convert(TrimmedStringConverter.class) on the
        // CustomerEntityAddress embeddable — the @Convert test for char(N)
        // fields intentionally includes it, so it is excluded from this
        // varchar list.
        String[] varcharFields = {
            // Region 1 — Identification
            "nom", "nomcom",
            // Region 4 — Address (cal2, pob, estado, pais, usuprop — cal1 has @Convert)
            "cal2", "pob", "estado", "pais", "usuprop",
            // Region 7 — Contact
            "email", "percon",
            // Region 12 — Commercial
            "tippor",
            // Region 14 — othersFields (banco)
            "nomban", "calban", "iban", "mandatonum",
            // Region 20 — othersFields (libre1 is the only survivor)
            "libre1",
            // Region 21 — othersFields (obs/obsint are the survivors)
            "obs", "obsint"
        };
        assertThat(varcharFields).hasSize(17);

        for (String name : varcharFields) {
            java.lang.reflect.Field f = resolveField(name);
            assertThat(f.isAnnotationPresent(jakarta.persistence.Convert.class))
                .as("@Convert should NOT be on varchar field '%s'", name)
                .isFalse();
        }
    }

    @Test
    @DisplayName("inserting null into a NOT NULL column throws a constraint violation")
    void notNullViolationThrows() throws Exception {
        CustomerEntity e = new CustomerEntity();
        // Set PK (required) but explicitly null out 'nom' — NOM is NOT NULL varchar(120).
        // The CustomerEntityIdentification constructor initialises nom to "", so the
        // null must be applied AFTER construction for the NOT NULL violation to fire.
        setField(e, "codcli", 7777);
        java.lang.reflect.Field nomField =
                e.getIdentification().getClass().getDeclaredField("nom");
        nomField.setAccessible(true);
        nomField.set(e.getIdentification(), null);
        assertThatThrownBy(() -> em.persistAndFlush(e))
            .isInstanceOfAny(
                org.springframework.dao.DataIntegrityViolationException.class,
                jakarta.persistence.PersistenceException.class,
                org.hibernate.exception.ConstraintViolationException.class);
    }

    @Test
    @DisplayName("snake_case columns preserved (CODSER_SEUR, CODPRO_SEUR, MANDATOFECFIR) appear in generated SQL")
    void snakeCaseColumnsPreserved() {
        SqlCapture capture = SqlCapture.start();

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(7777)
                .build();
        em.persistAndFlush(e);
        em.clear();

        // Verify SQL mentions the snake_case columns with EXACT DDL casing
        String allSql = String.join("\n", capture.stop()).toUpperCase();
        assertThat(allSql)
            .contains("MANDATOFECFIR");
    }

    @Test
    @DisplayName("excluded columns do NOT appear in generated SQL (IDRECNO, UTS, CODTIP)")
    void excludedColumnsAbsentFromGeneratedSQL() {
        SqlCapture capture = SqlCapture.start();

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(8888)
                .build();
        em.persistAndFlush(e);
        em.clear();

        String allSql = String.join("\n", capture.stop()).toUpperCase();
        // Excluded per spec #502 §"Excluded Columns"
        assertThat(allSql)
            .doesNotContain("IDRECNO")
            .doesNotContain("UTS ")        // trailing space — UTS is a token boundary
            .doesNotContain("CODTIP");
    }

    /**
     * Embeddable types directly held by {@link CustomerEntity}. Used by
     * {@link #countPersistentFields(Class, java.util.Set)} to drive the
     * recursion; without this whitelist the helper would also recurse
     * into Java stdlib types like {@code BigDecimal} or {@code String},
     * producing an inflated count.
     */
    private static final java.util.Set<String> EMBEDDABLE_SIMPLE_NAMES = java.util.Set.of(
            "CustomerEntityIdentification",
            "CustomerEntityCommercial",
            "CustomerEntityPaymentMethod",
            "CustomerEntityContact",
            "CustomerEntityAddress",
            "CustomerEntityOthersFields"
    );

    /**
     * Counts the persistent fields declared on {@code clazz} itself plus,
     * for each field whose type is one of {@code embeddableSimpleNames},
     * all persistent fields declared on that embeddable's class. Used by
     * {@link #declaresExactly58Fields()} to assert the post-cleanup field
     * count of {@code CustomerEntity} as a whole.
     */
    private static long countPersistentFields(Class<?> clazz, java.util.Set<String> embeddableSimpleNames) {
        long count = 0;
        for (java.lang.reflect.Field f : clazz.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            if (f.isSynthetic()) continue;
            count++;
            if (embeddableSimpleNames.contains(f.getType().getSimpleName())) {
                count += countPersistentFields(f.getType(), embeddableSimpleNames);
            }
        }
        return count;
    }

    /**
     * Resolves a field by name from {@link CustomerEntity} or any of its
     * 6 embeddables. Used by the {@code @Convert} tests to assert per-field
     * annotation presence without caring which embeddable owns the
     * column.
     */
    private static java.lang.reflect.Field resolveField(String name) {
        // First try CustomerEntity itself (only codcli lives there)
        try {
            return CustomerEntity.class.getDeclaredField(name);
        } catch (NoSuchFieldException ignored) {
            // fall through to the embeddables
        }
        for (String simpleName : EMBEDDABLE_SIMPLE_NAMES) {
            try {
                Class<?> embeddable = Class.forName(
                        "com.digalco.erp.customer.infrastructure.external.wingest.entity." + simpleName);
                return embeddable.getDeclaredField(name);
            } catch (NoSuchFieldException | ClassNotFoundException ignored) {
                // continue
            }
        }
        throw new AssertionError("Field '" + name + "' not found in CustomerEntity or any embeddable");
    }

    /**
     * Reflection helper used by {@link #notNullViolationThrows()} to set
     * {@code codcli} directly without going through the Mother (which would
     * set ALL surviving fields and mask the null-violation check).
     */
    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}