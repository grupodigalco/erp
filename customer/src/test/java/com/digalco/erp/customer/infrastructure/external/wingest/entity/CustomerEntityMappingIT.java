package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.CustomerJpaTestConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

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
}