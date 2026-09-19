package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.CustomerJpaTestConfiguration;
import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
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
 * <p>TASK-001 verified the test slice boots with H2 + JPA. TASK-003
 * retargeted {@code @EntityScan} to {@code com.digalco.erp.customer
 * .infrastructure.external.wingest.entity} (where {@link CustomerEntity} now
 * lives) and added the first field-mapped round-trip scenario
 * ({@code roundTripsIdentificacionPk}) covering Region 1 (Identificación / PK,
 * 4 fields). TASK-005a introduced {@link CustomerEntityMother} so each
 * scenario only sets the fields it cares about instead of carrying every
 * prior region's NOT NULL fields.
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
        assertThat(found.getNom()).isEqualTo("ACME S.L.");
        assertThat(found.getNomcom()).isEqualTo("ACME COMERCIAL");
        assertThat(found.getCif()).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("round-trips the 12 Identificación / Fiscal fields (Region 2)")
    void roundTripsIdentificacionFiscal() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234568)
                .withNom("FISCAL S.L.")
                .withCif("B99999999")
                .withTipivacli("M")
                .withTipivacl2(1)
                .withRegiva("R1")
                .withIdtax1("ES01")
                .withIdtax2("ES02")
                .withIdtax3("ES03")
                .withTipodni(1)
                .withIrpfbastot(1)
                .withCodact("ACT123456789")
                .withCodean("8400000000017")
                .withRegmerc("REGISTRO MERCANTIL MADRID")
                .withActividad("COMERCIO AL POR MAYOR")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234568);
        assertThat(found).isNotNull();
        assertThat(found.getTipivacli()).isEqualTo("M");
        assertThat(found.getTipivacl2()).isEqualTo(1);
        assertThat(found.getRegiva()).isEqualTo("R1");
        assertThat(found.getIdtax1()).isEqualTo("ES01");
        assertThat(found.getIdtax2()).isEqualTo("ES02");
        assertThat(found.getIdtax3()).isEqualTo("ES03");
        assertThat(found.getTipodni()).isEqualTo(1);
        assertThat(found.getIrpfbastot()).isEqualTo(1);
        assertThat(found.getCodact()).isEqualTo("ACT123456789");
        assertThat(found.getCodean()).isEqualTo("8400000000017");
        assertThat(found.getRegmerc()).isEqualTo("REGISTRO MERCANTIL MADRID");
        assertThat(found.getActividad()).isEqualTo("COMERCIO AL POR MAYOR");
    }

    @Test
    @DisplayName("round-trips the 10 Tipo / Clasificación fields (Region 3, includes booleans)")
    void roundTripsTipoClasificacion() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234569)
                .withTipcli("PAR")
                .withTarcli(6)
                .withActcom(true)
                .withGrufac(false)
                .withEnviado(true)
                .withEspecial(false)
                .withBloquear(true)
                .withCliint(false)
                .withInpararan(true)
                .withPunver(false)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234569);
        assertThat(found).isNotNull();
        assertThat(found.getTipcli()).isEqualTo("PAR");
        assertThat(found.getTarcli()).isEqualTo(6);
        assertThat(found.isActcom()).isTrue();
        assertThat(found.isGrufac()).isFalse();
        assertThat(found.isEnviado()).isTrue();
        assertThat(found.isEspecial()).isFalse();
        assertThat(found.isBloquear()).isTrue();
        assertThat(found.isCliint()).isFalse();
        assertThat(found.isInpararan()).isTrue();
        assertThat(found.isPunver()).isFalse();
    }

    @Test
    @DisplayName("round-trips the 13 Dirección / Principal + Envío fields (Regions 4-5)")
    void roundTripsDireccionPrincipalEnvio() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234570)
                .withCal1("CALLE REAL 1")
                .withCal2("PISO 2, OFICINA B")
                .withCodpos("28013")
                .withPob("MADRID")
                .withCodpais(34)
                .withEstado("MADRID")
                .withPais("ESPAÑA")
                .withCalenv("ALMACÉN NORTE")
                .withCalenv2("NAVE 5")
                .withCodposenv("08001")
                .withPobenv("BARCELONA")
                .withLatitudenv("41.3851N")
                .withLongitudenv("2.1734E")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234570);
        assertThat(found).isNotNull();
        assertThat(found.getCal1()).isEqualTo("CALLE REAL 1");
        assertThat(found.getCal2()).isEqualTo("PISO 2, OFICINA B");
        assertThat(found.getCodpos()).isEqualTo("28013");
        assertThat(found.getPob()).isEqualTo("MADRID");
        assertThat(found.getCodpais()).isEqualTo(34);
        assertThat(found.getEstado()).isEqualTo("MADRID");
        assertThat(found.getPais()).isEqualTo("ESPAÑA");
        assertThat(found.getCalenv()).isEqualTo("ALMACÉN NORTE");
        assertThat(found.getCalenv2()).isEqualTo("NAVE 5");
        assertThat(found.getCodposenv()).isEqualTo("08001");
        assertThat(found.getPobenv()).isEqualTo("BARCELONA");
        assertThat(found.getLatitudenv()).isEqualTo("41.3851N");
        assertThat(found.getLongitudenv()).isEqualTo("2.1734E");
    }

    @Test
    @DisplayName("round-trips the 4 Geolocalización fields (Region 6, ordgeo as Long)")
    void roundTripsGeolocalizacion() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234571)
                .withLatitud("40.4168N")
                .withLongitud("3.7038W")
                .withOrdgeo1(Long.MAX_VALUE)   // explicitly Long, not Integer
                .withOrdgeo2(-1L)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234571);
        assertThat(found).isNotNull();
        assertThat(found.getLatitud()).isEqualTo("40.4168N");
        assertThat(found.getLongitud()).isEqualTo("3.7038W");
        assertThat(found.getOrdgeo1()).isEqualTo(Long.MAX_VALUE);
        assertThat(found.getOrdgeo2()).isEqualTo(-1L);
        // Crucial: ordgeo must round-trip as Long, NOT Integer (which would overflow)
        assertThat(found.getOrdgeo1()).isInstanceOf(Long.class);
    }

    @Test
    @DisplayName("round-trips the 12 Contacto fields (Regions 7-8, incl. new codter)")
    void roundTripsContacto() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234572)
                .withTel1("+34 911 222 333  ")        // padded — verifies trim
                .withTel2("+34 911 222 334")
                .withFax("+34 911 222 335")
                .withFaxped("+34 911 222 336")
                .withTelex("TLX99999")
                .withEmail("contact@test.com")
                .withPercon("PERSONA TEST")
                .withAcc("ACC-001")
                .withLogin("test.user")
                .withPwd("PWD")
                .withCodusu("USRX")
                .withCodter("TERR-001  ")              // padded — verifies trim + new field
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234572);
        assertThat(found).isNotNull();
        assertThat(found.getTel1()).isEqualTo("+34 911 222 333");  // trimmed
        assertThat(found.getTel2()).isEqualTo("+34 911 222 334");
        assertThat(found.getFax()).isEqualTo("+34 911 222 335");
        assertThat(found.getFaxped()).isEqualTo("+34 911 222 336");
        assertThat(found.getTelex()).isEqualTo("TLX99999");
        assertThat(found.getEmail()).isEqualTo("contact@test.com");
        assertThat(found.getPercon()).isEqualTo("PERSONA TEST");
        assertThat(found.getAcc()).isEqualTo("ACC-001");
        assertThat(found.getLogin()).isEqualTo("test.user");
        assertThat(found.getPwd()).isEqualTo("PWD");
        assertThat(found.getCodusu()).isEqualTo("USRX");
        assertThat(found.getCodter()).isEqualTo("TERR-001");      // trimmed + NEW field
    }

    @Test
    @DisplayName("round-trips the 11 Comercial fields (Regions 9-10, first BigDecimal slice)")
    void roundTripsComercialRepsComisiones() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234573)
                .withCodrep(101)
                .withCodrep2(102)
                .withCodrep3(103)
                .withCodtra(201)               // transportista
                .withCodruta(50)
                .withRecorrido(1500)
                .withTancom(new BigDecimal("12.50"))
                .withTancom2(new BigDecimal("8.75"))
                .withTancom3(new BigDecimal("0.00"))
                .withTangasfin(new BigDecimal("5.25"))
                .withTanirpf(new BigDecimal("15.00"))
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234573);
        assertThat(found).isNotNull();
        assertThat(found.getCodrep()).isEqualTo(101);
        assertThat(found.getCodrep2()).isEqualTo(102);
        assertThat(found.getCodrep3()).isEqualTo(103);
        assertThat(found.getCodtra()).isEqualTo(201);
        assertThat(found.getCodruta()).isEqualTo(50);
        assertThat(found.getRecorrido()).isEqualTo(1500);
        assertThat(found.getTancom()).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(found.getTancom()).isInstanceOf(BigDecimal.class);
        assertThat(found.getTancom2()).isEqualByComparingTo(new BigDecimal("8.75"));
        assertThat(found.getTancom3()).isEqualByComparingTo(new BigDecimal("0.00"));
        assertThat(found.getTangasfin()).isEqualByComparingTo(new BigDecimal("5.25"));
        assertThat(found.getTanirpf()).isEqualByComparingTo(new BigDecimal("15.00"));
    }

    @Test
    @DisplayName("round-trips the 18 Comercial Descuentos+Configuración fields (Regions 11-12)")
    void roundTripsComercialDescuentosConfiguracion() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234574)
                .withCoddesfac(101)
                .withCoddespro(102)
                .withCodpreesp(103)
                .withCodprom(104)
                .withPromesp(1)
                .withTandespro(new BigDecimal("2.50"))
                .withTandesco1(new BigDecimal("15.75"))     // precision=6 scale=2
                .withTandesco2(new BigDecimal("999.99"))    // max precision=6 scale=2
                .withTipfac("E")                           // char(2) @Convert
                .withTippor("DESCUENTO POR PRONTO PAGO")
                .withSerfac(1)
                .withCopfac(2)
                .withCopalb(2)
                .withCanal("02")
                .withCoddiv("DIV")
                .withCodzon("ZONA")
                .withBornoservm("BSRV")
                .withCuecon("CTA-001")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234574);
        assertThat(found).isNotNull();
        assertThat(found.getCoddesfac()).isEqualTo(101);
        assertThat(found.getCoddespro()).isEqualTo(102);
        assertThat(found.getCodpreesp()).isEqualTo(103);
        assertThat(found.getCodprom()).isEqualTo(104);
        assertThat(found.getPromesp()).isEqualTo(1);
        assertThat(found.getTandespro()).isEqualByComparingTo(new BigDecimal("2.50"));
        assertThat(found.getTandesco1()).isEqualByComparingTo(new BigDecimal("15.75"));
        assertThat(found.getTandesco2()).isEqualByComparingTo(new BigDecimal("999.99"));
        assertThat(found.getTipfac()).isEqualTo("E");
        assertThat(found.getTippor()).isEqualTo("DESCUENTO POR PRONTO PAGO");
        assertThat(found.getSerfac()).isEqualTo(1);
        assertThat(found.getCopfac()).isEqualTo(2);
        assertThat(found.getCopalb()).isEqualTo(2);
        assertThat(found.getCanal()).isEqualTo("02");
        assertThat(found.getCoddiv()).isEqualTo("DIV");
        assertThat(found.getCodzon()).isEqualTo("ZONA");
        assertThat(found.getBornoservm()).isEqualTo("BSRV");
        assertThat(found.getCuecon()).isEqualTo("CTA-001");
    }

    @Test
    @DisplayName("round-trips the 8 Pago Método+Condiciones fields (Region 13)")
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
        assertThat(found.getForpag()).isEqualTo("01");
        assertThat(found.getPripag()).isEqualTo(30);
        assertThat(found.getNumpag()).isEqualTo(3);
        assertThat(found.getEntpag()).isEqualTo(15);
        assertThat(found.getDiapag1()).isEqualTo(15);
        assertThat(found.getDiapag2()).isEqualTo(30);
        assertThat(found.getNopagini1()).isEqualTo("00001");
        assertThat(found.getNopagfin1()).isEqualTo("00099");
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
        assertThat(found.getCodban()).isEqualTo("BANCO123456");
        assertThat(found.getNomban()).isEqualTo("BANCO SANTANDER");
        assertThat(found.getCalban()).isEqualTo("CALLE DEL BANCO 1");
        assertThat(found.getCodposban()).isEqualTo("28002");
        assertThat(found.getCompte()).isEqualTo("CTA-BANCO-001");
        assertThat(found.getIban()).isEqualTo("ES7621000418401234560123");
        assertThat(found.getSwift()).isEqualTo("BSCHESMMXXX");
        assertThat(found.getMandatonum()).isEqualTo("MANDATO-001");
        // The constructor sentinel — proves interpretation B works without any setter call
        assertThat(found.getMandatofecfir()).isEqualTo(LocalDateTime.of(1900, 1, 1, 0, 0));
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
        assertThat(found.getMandatofecfir()).isEqualTo(override);
    }

    @Test
    @DisplayName("round-trips the 4 Crédito/Riesgo fields (Region 15, riecon precision=19 scale=6)")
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
        assertThat(found.getRiecon()).isEqualByComparingTo(bigRisk);
        assertThat(found.getRiecon()).isInstanceOf(BigDecimal.class);
        assertThat(found.getNumpolcre()).isEqualTo("POL-2024-001");
        assertThat(found.getDiascob()).isEqualTo(45);
        assertThat(found.isDudoso()).isFalse();
    }

    @Test
    @DisplayName("round-trips the 3 Almacén/Origen fields (Region 16)")
    void roundTripsAlmacenOrigen() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234579)
                .withCodalm("ALM02")           // 5 chars
                .withOrigen("WEB")             // 4 chars
                .withBornoserv(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234579);
        assertThat(found).isNotNull();
        assertThat(found.getCodalm()).isEqualTo("ALM02");
        assertThat(found.getOrigen()).isEqualTo("WEB");
        assertThat(found.isBornoserv()).isTrue();
    }

    @Test
    @DisplayName("round-trips the 4 Web/Portal fields (Region 17)")
    void roundTripsWebPortal() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234580)
                .withCodidi("ENG")             // 3 chars (English)
                .withWebderech(5)
                .withWebnivel(3)
                .withPagweb("https://www.acme.com")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234580);
        assertThat(found).isNotNull();
        assertThat(found.getCodidi()).isEqualTo("ENG");
        assertThat(found.getWebderech()).isEqualTo(5);
        assertThat(found.getWebnivel()).isEqualTo(3);
        assertThat(found.getPagweb()).isEqualTo("https://www.acme.com");
    }

    @Test
    @DisplayName("audit datetime fields default to LocalDateTime.now() and sentinel fields default to 1900-01-01 (interpretation B)")
    void fechasAuditoriaConstructorDefaults() {
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        // Construct entity DIRECTLY (not via the Mother) so the constructor's
        // default values are NOT overwritten by the Mother's deterministic
        // defaults. The Mother uses fixed values for audit fields so other
        // tests are reproducible; for this test we need the constructor's
        // actual values.
        CustomerEntity fresh = new CustomerEntity();
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        // 5 audit fields are non-null and within ±1s of "now" (we capture
        // before/after around the constructor call to give a small tolerance
        // window). Use typed getters — the getField reflection helper was
        // removed in TASK-005a when the Mother was introduced.
        assertThat(fresh.getFecalt()).isNotNull();
        assertThat(fresh.getFecalt()).isBetween(before, after);
        assertThat(fresh.getTs()).isNotNull();
        assertThat(fresh.getTs()).isBetween(before, after);
        assertThat(fresh.getComts()).isNotNull();
        assertThat(fresh.getComts()).isBetween(before, after);
        assertThat(fresh.getTsenvsrv()).isNotNull();
        assertThat(fresh.getTsenvsrv()).isBetween(before, after);
        assertThat(fresh.getFecclinac()).isNotNull();
        assertThat(fresh.getFecclinac()).isBetween(before, after);

        // 3 sentinel fields are 1900-01-01T00:00 (mandatofecfir from
        // TASK-012, plus priven/ultven from this task)
        LocalDateTime sentinel = LocalDateTime.of(1900, 1, 1, 0, 0);
        assertThat(fresh.getMandatofecfir()).isEqualTo(sentinel);
        assertThat(fresh.getPriven()).isEqualTo(sentinel);
        assertThat(fresh.getUltven()).isEqualTo(sentinel);

        // Also verify the 3 sentinel values PERSIST through Hibernate
        // (constructor's sentinel reaches the DB). Persist via the Mother;
        // Mother's defaults for priven/ultven also equal the sentinel.
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234581)
                .build();
        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234581);
        assertThat(found.getMandatofecfir()).isEqualTo(sentinel);
        assertThat(found.getPriven()).isEqualTo(sentinel);
        assertThat(found.getUltven()).isEqualTo(sentinel);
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
        found.setNom("NEW NAME");
        em.persistAndFlush(found);
        em.clear();

        CustomerEntity updated = em.find(CustomerEntity.class, 1234582);
        // comts should be >= initialComts + 50ms (Hibernate updates it on the
        // UPDATE statement)
        assertThat(updated.getComts()).isAfter(initialComts);
    }

    @Test
    @DisplayName("priven is writable from Java — setter overrides the constructor sentinel")
    void privenWritableFromJava() {
        LocalDateTime override = LocalDateTime.of(2024, 6, 15, 10, 30, 0);

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234583)
                .withPriven(override)
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234583);
        assertThat(found.getPriven()).isEqualTo(override);
    }

    @Test
    @DisplayName("round-trips the 10 Libres+Observaciones MAX fields (Regions 20-21)")
    void roundTripsLibresObservaciones() {
        // Build a long string (1000 chars) to prove MAX storage works
        String longObs = "X".repeat(1000);

        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234584)
                .withLibre1("LIBRE1-TEST")
                .withLibre2("LIBRE2-TEST")
                .withLibre3("LIBRE3-TEST")
                .withLibre4("LIBRE4-TEST")
                .withLibre5("LIBRE5-TEST")
                .withObs(longObs)
                .withAviso("AVISO-TEST")
                .withAvisoadm("AVISOADM-TEST")
                .withObsint("OBSINT-TEST")
                .withAvisopick("AVISOPICK-TEST")
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234584);
        assertThat(found).isNotNull();
        assertThat(found.getLibre1()).isEqualTo("LIBRE1-TEST");
        assertThat(found.getLibre2()).isEqualTo("LIBRE2-TEST");
        assertThat(found.getLibre3()).isEqualTo("LIBRE3-TEST");
        assertThat(found.getLibre4()).isEqualTo("LIBRE4-TEST");
        assertThat(found.getLibre5()).isEqualTo("LIBRE5-TEST");
        assertThat(found.getObs()).hasSize(1000).isEqualTo(longObs);
        assertThat(found.getAviso()).isEqualTo("AVISO-TEST");
        assertThat(found.getAvisoadm()).isEqualTo("AVISOADM-TEST");
        assertThat(found.getObsint()).isEqualTo("OBSINT-TEST");
        assertThat(found.getAvisopick()).isEqualTo("AVISOPICK-TEST");
    }

    @Test
    @DisplayName("round-trips the 8 Formatos+Custom-extra fields (Regions 22-23)")
    void roundTripsFormatosCustomExtra() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234585)
                .withFormatofac("FMT-FAC-A4")
                .withFormatoalb("FMT-ALB-A5")
                .withFormatoped("FMT-PED-A4")
                .withFormatopre("FMT-PRE-LETTER")
                .withUsuprop("DEFAULT USER PROP")                  // varchar(MAX)
                .withHorarioent("L-V 09:00-18:00")
                .withEtifrx("ETIQUETA FRX TEST")
                .withEmailfac("facturas@example.com")              // varchar(100) up to 100 chars
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234585);
        assertThat(found).isNotNull();
        assertThat(found.getFormatofac()).isEqualTo("FMT-FAC-A4");
        assertThat(found.getFormatoalb()).isEqualTo("FMT-ALB-A5");
        assertThat(found.getFormatoped()).isEqualTo("FMT-PED-A4");
        assertThat(found.getFormatopre()).isEqualTo("FMT-PRE-LETTER");
        assertThat(found.getUsuprop()).isEqualTo("DEFAULT USER PROP");
        assertThat(found.getHorarioent()).isEqualTo("L-V 09:00-18:00");
        assertThat(found.getEtifrx()).isEqualTo("ETIQUETA FRX TEST");
        assertThat(found.getEmailfac()).isEqualTo("facturas@example.com");
    }

    @Test
    @DisplayName("round-trips the 14 Flags e-factura fields (Region 24, all boolean)")
    void roundTripsFlagsEFactura() {
        // Two rows with opposite boolean patterns to prove all 14 booleans
        // are independently settable and round-trippable.
        CustomerEntity row1 = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234586)
                .withIvaincv(true)
                .withFacmail(true)
                .withForfac(true)
                .withFacfirdig(true)
                .withFacturae(true)
                .withForint(true)
                .withFacclifac(true)
                .withAlbmail(true)
                .withAlbnoval(true)
                .withEntpar(true)
                .withScrap(true)
                .withPacking(true)
                .withObsoleto(true)
                .withEsvies(true)
                .build();

        em.persistAndFlush(row1);
        em.clear();

        CustomerEntity found1 = em.find(CustomerEntity.class, 1234586);
        assertThat(found1).isNotNull();
        assertThat(found1.isIvaincv()).isTrue();
        assertThat(found1.isFacmail()).isTrue();
        assertThat(found1.isForfac()).isTrue();
        assertThat(found1.isFacfirdig()).isTrue();
        assertThat(found1.isFacturae()).isTrue();
        assertThat(found1.isForint()).isTrue();
        assertThat(found1.isFacclifac()).isTrue();
        assertThat(found1.isAlbmail()).isTrue();
        assertThat(found1.isAlbnoval()).isTrue();
        assertThat(found1.isEntpar()).isTrue();
        assertThat(found1.isScrap()).isTrue();
        assertThat(found1.isPacking()).isTrue();
        assertThat(found1.isObsoleto()).isTrue();
        assertThat(found1.isEsvies()).isTrue();

        // A second row with the OPPOSITE pattern to prove all 14 are independently settable
        CustomerEntity row2 = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234587)
                // Defaults for all 14 are false (per Mother's defaultFieldValues)
                .build();

        em.persistAndFlush(row2);
        em.clear();

        CustomerEntity found2 = em.find(CustomerEntity.class, 1234587);
        assertThat(found2.isIvaincv()).isFalse();
        assertThat(found2.isFacmail()).isFalse();
        assertThat(found2.isForfac()).isFalse();
        assertThat(found2.isFacfirdig()).isFalse();
        assertThat(found2.isFacturae()).isFalse();
        assertThat(found2.isForint()).isFalse();
        assertThat(found2.isFacclifac()).isFalse();
        assertThat(found2.isAlbmail()).isFalse();
        assertThat(found2.isAlbnoval()).isFalse();
        assertThat(found2.isEntpar()).isFalse();
        assertThat(found2.isScrap()).isFalse();
        assertThat(found2.isPacking()).isFalse();
        assertThat(found2.isObsoleto()).isFalse();
        assertThat(found2.isEsvies()).isFalse();
    }

    @Test
    @DisplayName("round-trips the 12 Otros fields (Region 25, incl. snake_case + new fields)")
    void roundTripsOtros() {
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234588)
                .withCondentr("OPER")                         // 4 chars (within char(4))
                .withMargenstock(15)
                .withCodope(999)
                .withCodserSeur(1001)                          // snake_case column
                .withCodproSeur(2002)                          // snake_case column
                .withConrie(true)
                .withInchscode(true)
                .withEditable(true)
                .withIpnr(false)
                .withDesope("OPERACION ESPECIAL")
                .withCodclifac(7777777)                        // NEW in spec revision
                .withSiiclasope(1)                              // NEW in spec revision
                .build();

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234588);
        assertThat(found).isNotNull();
        assertThat(found.getCondentr()).isEqualTo("OPER");
        assertThat(found.getMargenstock()).isEqualTo(15);
        assertThat(found.getCodope()).isEqualTo(999);
        assertThat(found.getCodserSeur()).isEqualTo(1001);
        assertThat(found.getCodproSeur()).isEqualTo(2002);
        assertThat(found.isConrie()).isTrue();
        assertThat(found.isInchscode()).isTrue();
        assertThat(found.isEditable()).isTrue();
        assertThat(found.isIpnr()).isFalse();
        assertThat(found.getDesope()).isEqualTo("OPERACION ESPECIAL");
        assertThat(found.getCodclifac()).isEqualTo(7777777);
        assertThat(found.getSiiclasope()).isEqualTo(1);
    }

    // =========================================================================
    // Full-assertion scenarios (TASK-021) — verify the entity matches the spec
    // from outside-in, independent of any per-region IT scenario.
    // =========================================================================

    @Test
    @DisplayName("declares exactly 163 persistent fields (reflection count)")
    void declaresExactly163Fields() {
        long count = java.util.Arrays.stream(CustomerEntity.class.getDeclaredFields())
                .filter(f -> !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                .filter(f -> !f.isSynthetic())
                .count();
        assertThat(count).isEqualTo(163);
    }

    @Test
    @DisplayName("@Convert present on all 43 char(N) fields")
    void convertPresentOnCharFields() {
        // 43 char(N) fields per REQ-CE-006 positive list (locked in spec #502 revision)
        String[] charFields = {
            // Region 1
            "cif",
            // Region 2
            "tipivacli", "regiva", "idtax1", "idtax2", "idtax3", "codact", "codean",
            // Region 3
            "tipcli",
            // Region 4 + 5
            "codpos", "calenv", "codposenv", "latitudenv", "longitudenv",
            // Region 6
            "latitud", "longitud",
            // Region 7 + 8
            "tel1", "tel2", "fax", "faxped", "telex",
            "acc", "pwd", "codusu", "codter",
            // Region 12
            "tipfac", "canal", "coddiv", "codzon", "bornoservm", "cuecon",
            // Region 13
            "forpag", "nopagini1", "nopagfin1",
            // Region 14
            "codban", "codposban", "compte", "swift",
            // Region 15
            "numpolcre",
            // Region 16
            "codalm", "origen",
            // Region 17
            "codidi",
            // Region 25
            "condentr"
        };
        assertThat(charFields).hasSize(43);

        for (String name : charFields) {
            java.lang.reflect.Field f;
            try {
                f = CustomerEntity.class.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                throw new AssertionError("Missing field: " + name, e);
            }
            jakarta.persistence.Convert conv = f.getAnnotation(jakarta.persistence.Convert.class);
            assertThat(conv)
                .as("@Convert missing on char(N) field '%s'", name)
                .isNotNull();
            assertThat(conv.converter()).isEqualTo(TrimmedStringConverter.class);
        }
    }

    @Test
    @DisplayName("@Convert absent on all 39 varchar/varchar(MAX) fields")
    void convertAbsentOnVarcharFields() {
        // 39 varchar/varchar(MAX) fields per REQ-CE-006 negative list (locked in spec #502 revision).
        // NOTE: the orchestrator's draft of this scenario claimed 43 fields, but the spec
        // authoritative count is 39; this list reflects the spec exactly. Added `desope`
        // (Region 25, varchar(200)) which was missing from the orchestrator's draft.
        String[] varcharFields = {
            // Region 1
            "nom", "nomcom",
            // Region 2
            "regmerc", "actividad",
            // Region 4 + 5
            "cal1", "cal2", "calenv2", "pob", "pobenv", "estado", "pais",
            // Region 7 + 8
            "email", "percon", "login",
            // Region 12
            "tippor",
            // Region 14
            "nomban", "calban", "iban", "mandatonum",
            // Region 17
            "pagweb",
            // Region 20 — Libres
            "libre1", "libre2", "libre3", "libre4", "libre5",
            // Region 21 — Observaciones MAX (5)
            "obs", "aviso", "avisoadm", "obsint", "avisopick",
            // Region 22 — Formatos
            "formatofac", "formatoalb", "formatoped", "formatopre",
            // Region 23 — Custom-extra (incl. usuprop MAX)
            "usuprop", "horarioent", "etifrx", "emailfac",
            // Region 25 — Otros (desope is the only varchar field added by Region 25)
            "desope"
        };
        assertThat(varcharFields).hasSize(39);

        for (String name : varcharFields) {
            java.lang.reflect.Field f;
            try {
                f = CustomerEntity.class.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                throw new AssertionError("Missing field: " + name, e);
            }
            assertThat(f.isAnnotationPresent(jakarta.persistence.Convert.class))
                .as("@Convert should NOT be on varchar field '%s'", name)
                .isFalse();
        }
    }

    @Test
    @DisplayName("inserting null into a NOT NULL column throws a constraint violation")
    void notNullViolationThrows() throws Exception {
        CustomerEntity e = new CustomerEntity();
        // Set PK (required) but leave 'nom' null — NOM is NOT NULL varchar(120)
        setField(e, "codcli", 7777);
        assertThatThrownBy(() -> em.persistAndFlush(e))
            .isInstanceOfAny(
                org.springframework.dao.DataIntegrityViolationException.class,
                jakarta.persistence.PersistenceException.class,
                org.hibernate.exception.ConstraintViolationException.class);
    }

    @Test
    @DisplayName("source declares exactly 25 region marker comments")
    void declares25RegionMarkers() throws java.io.IOException {
        // NOTE: the orchestrator's draft used the pattern `// --- ... ---`, but the actual
        // entity uses `// N. <Region name>` headers (one per region, N from 1 to 25).
        // Adjusted the regex to match the real entity pattern; the assertion still
        // verifies 25 regions exist, which is the spirit of REQ-CE-011.
        String src = new String(
            java.nio.file.Files.readAllBytes(
                java.nio.file.Path.of("src/main/java/com/digalco/erp/customer/infrastructure/external/wingest/entity/CustomerEntity.java")),
            java.nio.charset.StandardCharsets.UTF_8);
        long regionCount = src.lines()
            .filter(l -> l.matches(".*//\\s+\\d+\\.\\s.*"))
            .count();
        assertThat(regionCount).isEqualTo(25);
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
            .contains("CODSER_SEUR")
            .contains("CODPRO_SEUR")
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
     * Reflection helper used ONLY by {@link #notNullViolationThrows()} to set
     * {@code codcli} directly without going through the Mother (which would
     * set ALL 163 fields and mask the null-violation check). Removed in
     * TASK-005a when the Mother was introduced; re-added here for TASK-021's
     * global-verification scenarios.
     */
    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}