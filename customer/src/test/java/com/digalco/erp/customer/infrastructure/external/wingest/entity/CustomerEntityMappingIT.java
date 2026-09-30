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
        assertThat(found.getIdentification().getNom()).isEqualTo("ACME S.L.");
        assertThat(found.getIdentification().getNomcom()).isEqualTo("ACME COMERCIAL");
        assertThat(found.getIdentification().getCif()).isEqualTo("B12345678");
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
        assertThat(found.getOthersFields().getTipivacli()).isEqualTo("M");
        assertThat(found.getOthersFields().getTipivacl2()).isEqualTo(1);
        assertThat(found.getIdentification().getRegiva()).isEqualTo("R1");
        assertThat(found.getOthersFields().getIdtax1()).isEqualTo("ES01");
        assertThat(found.getOthersFields().getIdtax2()).isEqualTo("ES02");
        assertThat(found.getOthersFields().getIdtax3()).isEqualTo("ES03");
        assertThat(found.getIdentification().getTipodni()).isEqualTo(1);
        assertThat(found.getOthersFields().getIrpfbastot()).isEqualTo(1);
        assertThat(found.getOthersFields().getCodact()).isEqualTo("ACT123456789");
        assertThat(found.getOthersFields().getCodean()).isEqualTo("8400000000017");
        assertThat(found.getOthersFields().getRegmerc()).isEqualTo("REGISTRO MERCANTIL MADRID");
        assertThat(found.getOthersFields().getActividad()).isEqualTo("COMERCIO AL POR MAYOR");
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
        assertThat(found.getCommercial().getTipcli()).isEqualTo("PAR");
        assertThat(found.getOthersFields().getTarcli()).isEqualTo(6);
        assertThat(found.getOthersFields().isActcom()).isTrue();
        assertThat(found.getOthersFields().isGrufac()).isFalse();
        assertThat(found.getOthersFields().isEnviado()).isTrue();
        assertThat(found.getOthersFields().isEspecial()).isFalse();
        assertThat(found.getOthersFields().isBloquear()).isTrue();
        assertThat(found.getOthersFields().isCliint()).isFalse();
        assertThat(found.getOthersFields().isInpararan()).isTrue();
        assertThat(found.getOthersFields().isPunver()).isFalse();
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
        assertThat(found.getAddress().getCal1()).isEqualTo("CALLE REAL 1");
        assertThat(found.getAddress().getCal2()).isEqualTo("PISO 2, OFICINA B");
        assertThat(found.getAddress().getCodpos()).isEqualTo("28013");
        assertThat(found.getAddress().getPob()).isEqualTo("MADRID");
        assertThat(found.getAddress().getEstado()).isEqualTo("MADRID");
        assertThat(found.getAddress().getPais()).isEqualTo("ESPAÑA");
        assertThat(found.getOthersFields().getCalenv()).isEqualTo("ALMACÉN NORTE");
        assertThat(found.getOthersFields().getCalenv2()).isEqualTo("NAVE 5");
        assertThat(found.getOthersFields().getCodposenv()).isEqualTo("08001");
        assertThat(found.getOthersFields().getPobenv()).isEqualTo("BARCELONA");
        assertThat(found.getOthersFields().getLatitudenv()).isEqualTo("41.3851N");
        assertThat(found.getOthersFields().getLongitudenv()).isEqualTo("2.1734E");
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
        assertThat(found.getOthersFields().getLatitud()).isEqualTo("40.4168N");
        assertThat(found.getOthersFields().getLongitud()).isEqualTo("3.7038W");
        assertThat(found.getOthersFields().getOrdgeo1()).isEqualTo(Long.MAX_VALUE);
        assertThat(found.getOthersFields().getOrdgeo2()).isEqualTo(-1L);
        // Crucial: ordgeo must round-trip as Long, NOT Integer (which would overflow)
        assertThat(found.getOthersFields().getOrdgeo1()).isInstanceOf(Long.class);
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
        assertThat(found.getContact().getTel1()).isEqualTo("+34 911 222 333");  // trimmed
        assertThat(found.getOthersFields().getTel2()).isEqualTo("+34 911 222 334");
        assertThat(found.getOthersFields().getFax()).isEqualTo("+34 911 222 335");
        assertThat(found.getOthersFields().getFaxped()).isEqualTo("+34 911 222 336");
        assertThat(found.getOthersFields().getTelex()).isEqualTo("TLX99999");
        assertThat(found.getContact().getEmail()).isEqualTo("contact@test.com");
        assertThat(found.getContact().getPercon()).isEqualTo("PERSONA TEST");
        assertThat(found.getOthersFields().getAcc()).isEqualTo("ACC-001");
        assertThat(found.getOthersFields().getLogin()).isEqualTo("test.user");
        assertThat(found.getOthersFields().getPwd()).isEqualTo("PWD");
        assertThat(found.getOthersFields().getCodusu()).isEqualTo("USRX");
        assertThat(found.getOthersFields().getCodter()).isEqualTo("TERR-001");      // trimmed + NEW field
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
        assertThat(found.getCommercial().getCodrep()).isEqualTo(101);
        assertThat(found.getOthersFields().getCodrep2()).isEqualTo(102);
        assertThat(found.getOthersFields().getCodrep3()).isEqualTo(103);
        assertThat(found.getOthersFields().getCodtra()).isEqualTo(201);
        assertThat(found.getOthersFields().getCodruta()).isEqualTo(50);
        assertThat(found.getOthersFields().getRecorrido()).isEqualTo(1500);
        assertThat(found.getOthersFields().getTancom()).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(found.getOthersFields().getTancom()).isInstanceOf(BigDecimal.class);
        assertThat(found.getOthersFields().getTancom2()).isEqualByComparingTo(new BigDecimal("8.75"));
        assertThat(found.getOthersFields().getTancom3()).isEqualByComparingTo(new BigDecimal("0.00"));
        assertThat(found.getOthersFields().getTangasfin()).isEqualByComparingTo(new BigDecimal("5.25"));
        assertThat(found.getIdentification().getTanirpf()).isEqualByComparingTo(new BigDecimal("15.00"));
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
        assertThat(found.getOthersFields().getCoddesfac()).isEqualTo(101);
        assertThat(found.getOthersFields().getCoddespro()).isEqualTo(102);
        assertThat(found.getOthersFields().getCodpreesp()).isEqualTo(103);
        assertThat(found.getOthersFields().getCodprom()).isEqualTo(104);
        assertThat(found.getOthersFields().getPromesp()).isEqualTo(1);
        assertThat(found.getOthersFields().getTandespro()).isEqualByComparingTo(new BigDecimal("2.50"));
        assertThat(found.getOthersFields().getTandesco1()).isEqualByComparingTo(new BigDecimal("15.75"));
        assertThat(found.getOthersFields().getTandesco2()).isEqualByComparingTo(new BigDecimal("999.99"));
        assertThat(found.getCommercial().getTipfac()).isEqualTo("E");
        assertThat(found.getCommercial().getTippor()).isEqualTo("DESCUENTO POR PRONTO PAGO");
        assertThat(found.getOthersFields().getSerfac()).isEqualTo(1);
        assertThat(found.getOthersFields().getCopfac()).isEqualTo(2);
        assertThat(found.getOthersFields().getCopalb()).isEqualTo(2);
        assertThat(found.getOthersFields().getCanal()).isEqualTo("02");
        assertThat(found.getOthersFields().getCoddiv()).isEqualTo("DIV");
        assertThat(found.getOthersFields().getCodzon()).isEqualTo("ZONA");
        assertThat(found.getOthersFields().getBornoservm()).isEqualTo("BSRV");
        assertThat(found.getOthersFields().getCuecon()).isEqualTo("CTA-001");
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
        assertThat(found.getPaymentMethod().getForpag()).isEqualTo("01");
        assertThat(found.getOthersFields().getPripag()).isEqualTo(30);
        assertThat(found.getOthersFields().getNumpag()).isEqualTo(3);
        assertThat(found.getOthersFields().getEntpag()).isEqualTo(15);
        assertThat(found.getPaymentMethod().getDiapag1()).isEqualTo(15);
        assertThat(found.getPaymentMethod().getDiapag2()).isEqualTo(30);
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
        assertThat(found.getCommercial().getRiecon()).isEqualByComparingTo(bigRisk);
        assertThat(found.getCommercial().getRiecon()).isInstanceOf(BigDecimal.class);
        assertThat(found.getOthersFields().getNumpolcre()).isEqualTo("POL-2024-001");
        assertThat(found.getOthersFields().getDiascob()).isEqualTo(45);
        assertThat(found.getOthersFields().isDudoso()).isFalse();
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
        assertThat(found.getOthersFields().getCodalm()).isEqualTo("ALM02");
        assertThat(found.getOthersFields().getOrigen()).isEqualTo("WEB");
        assertThat(found.getOthersFields().isBornoserv()).isTrue();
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
        assertThat(found.getOthersFields().getCodidi()).isEqualTo("ENG");
        assertThat(found.getOthersFields().getWebderech()).isEqualTo(5);
        assertThat(found.getOthersFields().getWebnivel()).isEqualTo(3);
        assertThat(found.getOthersFields().getPagweb()).isEqualTo("https://www.acme.com");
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
        assertThat(fresh.getOthersFields().getFecalt()).isNotNull();
        assertThat(fresh.getOthersFields().getFecalt()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getTs()).isNotNull();
        assertThat(fresh.getOthersFields().getTs()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getComts()).isNotNull();
        assertThat(fresh.getOthersFields().getComts()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getTsenvsrv()).isNotNull();
        assertThat(fresh.getOthersFields().getTsenvsrv()).isBetween(before, after);
        assertThat(fresh.getOthersFields().getFecclinac()).isNotNull();
        assertThat(fresh.getOthersFields().getFecclinac()).isBetween(before, after);

        // 3 sentinel fields are 1900-01-01T00:00 (mandatofecfir from
        // TASK-012, plus priven/ultven from this task)
        LocalDateTime sentinel = LocalDateTime.of(1900, 1, 1, 0, 0);
        assertThat(fresh.getOthersFields().getMandatofecfir()).isEqualTo(sentinel);
        assertThat(fresh.getOthersFields().getPriven()).isEqualTo(sentinel);
        assertThat(fresh.getOthersFields().getUltven()).isEqualTo(sentinel);

        // Also verify the 3 sentinel values PERSIST through Hibernate
        // (constructor's sentinel reaches the DB). Persist via the Mother;
        // Mother's defaults for priven/ultven also equal the sentinel.
        CustomerEntity e = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234581)
                .build();
        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234581);
        assertThat(found.getOthersFields().getMandatofecfir()).isEqualTo(sentinel);
        assertThat(found.getOthersFields().getPriven()).isEqualTo(sentinel);
        assertThat(found.getOthersFields().getUltven()).isEqualTo(sentinel);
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
        assertThat(found.getOthersFields().getPriven()).isEqualTo(override);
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
        assertThat(found.getOthersFields().getLibre1()).isEqualTo("LIBRE1-TEST");
        assertThat(found.getOthersFields().getLibre2()).isEqualTo("LIBRE2-TEST");
        assertThat(found.getOthersFields().getLibre3()).isEqualTo("LIBRE3-TEST");
        assertThat(found.getOthersFields().getLibre4()).isEqualTo("LIBRE4-TEST");
        assertThat(found.getOthersFields().getLibre5()).isEqualTo("LIBRE5-TEST");
        assertThat(found.getOthersFields().getObs()).hasSize(1000).isEqualTo(longObs);
        assertThat(found.getOthersFields().getAviso()).isEqualTo("AVISO-TEST");
        assertThat(found.getOthersFields().getAvisoadm()).isEqualTo("AVISOADM-TEST");
        assertThat(found.getOthersFields().getObsint()).isEqualTo("OBSINT-TEST");
        assertThat(found.getOthersFields().getAvisopick()).isEqualTo("AVISOPICK-TEST");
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
        assertThat(found.getOthersFields().getFormatofac()).isEqualTo("FMT-FAC-A4");
        assertThat(found.getOthersFields().getFormatoalb()).isEqualTo("FMT-ALB-A5");
        assertThat(found.getOthersFields().getFormatoped()).isEqualTo("FMT-PED-A4");
        assertThat(found.getOthersFields().getFormatopre()).isEqualTo("FMT-PRE-LETTER");
        assertThat(found.getAddress().getUsuprop()).isEqualTo("DEFAULT USER PROP");
        assertThat(found.getOthersFields().getHorarioent()).isEqualTo("L-V 09:00-18:00");
        assertThat(found.getOthersFields().getEtifrx()).isEqualTo("ETIQUETA FRX TEST");
        assertThat(found.getOthersFields().getEmailfac()).isEqualTo("facturas@example.com");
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
        assertThat(found1.getOthersFields().isIvaincv()).isTrue();
        assertThat(found1.getOthersFields().isFacmail()).isTrue();
        assertThat(found1.getOthersFields().isForfac()).isTrue();
        assertThat(found1.getOthersFields().isFacfirdig()).isTrue();
        assertThat(found1.getOthersFields().isFacturae()).isTrue();
        assertThat(found1.getOthersFields().isForint()).isTrue();
        assertThat(found1.getOthersFields().isFacclifac()).isTrue();
        assertThat(found1.getOthersFields().isAlbmail()).isTrue();
        assertThat(found1.getOthersFields().isAlbnoval()).isTrue();
        assertThat(found1.getOthersFields().isEntpar()).isTrue();
        assertThat(found1.getOthersFields().isScrap()).isTrue();
        assertThat(found1.getOthersFields().isPacking()).isTrue();
        assertThat(found1.getOthersFields().isObsoleto()).isTrue();
        assertThat(found1.getOthersFields().isEsvies()).isTrue();

        // A second row with the OPPOSITE pattern to prove all 14 are independently settable
        CustomerEntity row2 = CustomerEntityMother.aValidCustomer()
                .withCodcli(1234587)
                // Defaults for all 14 are false (per Mother's defaultFieldValues)
                .build();

        em.persistAndFlush(row2);
        em.clear();

        CustomerEntity found2 = em.find(CustomerEntity.class, 1234587);
        assertThat(found2.getOthersFields().isIvaincv()).isFalse();
        assertThat(found2.getOthersFields().isFacmail()).isFalse();
        assertThat(found2.getOthersFields().isForfac()).isFalse();
        assertThat(found2.getOthersFields().isFacfirdig()).isFalse();
        assertThat(found2.getOthersFields().isFacturae()).isFalse();
        assertThat(found2.getOthersFields().isForint()).isFalse();
        assertThat(found2.getOthersFields().isFacclifac()).isFalse();
        assertThat(found2.getOthersFields().isAlbmail()).isFalse();
        assertThat(found2.getOthersFields().isAlbnoval()).isFalse();
        assertThat(found2.getOthersFields().isEntpar()).isFalse();
        assertThat(found2.getOthersFields().isScrap()).isFalse();
        assertThat(found2.getOthersFields().isPacking()).isFalse();
        assertThat(found2.getOthersFields().isObsoleto()).isFalse();
        assertThat(found2.getOthersFields().isEsvies()).isFalse();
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
        assertThat(found.getOthersFields().getCondentr()).isEqualTo("OPER");
        assertThat(found.getOthersFields().getMargenstock()).isEqualTo(15);
        assertThat(found.getOthersFields().getCodope()).isEqualTo(999);
        assertThat(found.getOthersFields().getCodserSeur()).isEqualTo(1001);
        assertThat(found.getOthersFields().getCodproSeur()).isEqualTo(2002);
        assertThat(found.getCommercial().isConrie()).isTrue();
        assertThat(found.getOthersFields().isInchscode()).isTrue();
        assertThat(found.getOthersFields().isEditable()).isTrue();
        assertThat(found.getOthersFields().isIpnr()).isFalse();
        assertThat(found.getOthersFields().getDesope()).isEqualTo("OPERACION ESPECIAL");
        assertThat(found.getOthersFields().getCodclifac()).isEqualTo(7777777);
        assertThat(found.getOthersFields().getSiiclasope()).isEqualTo(1);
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