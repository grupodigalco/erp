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
 * 4 fields).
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
    void roundTripsIdentificacionPk() throws Exception {
        CustomerEntity e = new CustomerEntity();
        setField(e, "codcli", 1234567);
        setField(e, "nom", "ACME S.L.");
        setField(e, "nomcom", "ACME COMERCIAL");
        setField(e, "cif", "B12345678");

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, Integer.valueOf(1234567));
        assertThat(found).isNotNull();
        assertThat(getField(found, "nom")).isEqualTo("ACME S.L.");
        assertThat(getField(found, "nomcom")).isEqualTo("ACME COMERCIAL");
        assertThat(getField(found, "cif")).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("round-trips the 12 Identificación / Fiscal fields (Region 2)")
    void roundTripsIdentificacionFiscal() throws Exception {
        CustomerEntity e = new CustomerEntity();
        setField(e, "codcli", 1234568); // different PK from Region 1 scenario
        setField(e, "nom", "FISCAL S.L.");
        setField(e, "nomcom", "FISCAL COMERCIAL");
        setField(e, "cif", "B99999999");
        setField(e, "tipivacli", "M");
        setField(e, "tipivacl2", 1);
        setField(e, "regiva", "R1");
        setField(e, "idtax1", "ES01");
        setField(e, "idtax2", "ES02");
        setField(e, "idtax3", "ES03");
        setField(e, "tipodni", 1);
        setField(e, "irpfbastot", 1);
        setField(e, "codact", "ACT123456789");
        setField(e, "codean", "8400000000017");
        setField(e, "regmerc", "REGISTRO MERCANTIL MADRID");
        setField(e, "actividad", "COMERCIO AL POR MAYOR");

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234568);
        assertThat(found).isNotNull();
        assertThat(getField(found, "tipivacli")).isEqualTo("M");
        assertThat(getField(found, "tipivacl2")).isEqualTo(1);
        assertThat(getField(found, "regiva")).isEqualTo("R1");
        assertThat(getField(found, "idtax1")).isEqualTo("ES01");
        assertThat(getField(found, "idtax2")).isEqualTo("ES02");
        assertThat(getField(found, "idtax3")).isEqualTo("ES03");
        assertThat(getField(found, "tipodni")).isEqualTo(1);
        assertThat(getField(found, "irpfbastot")).isEqualTo(1);
        assertThat(getField(found, "codact")).isEqualTo("ACT123456789");
        assertThat(getField(found, "codean")).isEqualTo("8400000000017");
        assertThat(getField(found, "regmerc")).isEqualTo("REGISTRO MERCANTIL MADRID");
        assertThat(getField(found, "actividad")).isEqualTo("COMERCIO AL POR MAYOR");
    }

    @Test
    @DisplayName("round-trips the 10 Tipo / Clasificación fields (Region 3, includes booleans)")
    void roundTripsTipoClasificacion() throws Exception {
        CustomerEntity e = new CustomerEntity();
        // Region 1 (PK + name) — required as NOT NULL identifiers
        setField(e, "codcli", 1234569);
        setField(e, "nom", "TIPO S.L.");
        setField(e, "nomcom", "TIPO COMERCIAL");
        setField(e, "cif", "B11111111");
        // Region 2 — required as NOT NULL fields carried over for context
        setField(e, "tipivacli", "G");
        setField(e, "tipivacl2", 1);
        setField(e, "regiva", "R2");
        setField(e, "idtax1", "ES11");
        setField(e, "idtax2", "ES12");
        setField(e, "idtax3", "ES13");
        setField(e, "tipodni", 1);
        setField(e, "irpfbastot", 1);
        setField(e, "codact", "ACT987654321");
        setField(e, "codean", "8400000000024");
        setField(e, "regmerc", "REGISTRO MERCANTIL BARCELONA");
        setField(e, "actividad", "COMERCIO AL POR MENOR");
        // Region 3 — the actual subject of this scenario
        setField(e, "tipcli", "PAR");
        setField(e, "tarcli", 6);
        setField(e, "actcom", true);
        setField(e, "grufac", false);
        setField(e, "enviado", true);
        setField(e, "especial", false);
        setField(e, "bloquear", true);
        setField(e, "cliint", false);
        setField(e, "inpararan", true);
        setField(e, "punver", false);

        em.persistAndFlush(e);
        em.clear();

        CustomerEntity found = em.find(CustomerEntity.class, 1234569);
        assertThat(found).isNotNull();
        assertThat(getField(found, "tipcli")).isEqualTo("PAR");
        assertThat(getField(found, "tarcli")).isEqualTo(6);
        assertThat(getField(found, "actcom")).isEqualTo(true);
        assertThat(getField(found, "grufac")).isEqualTo(false);
        assertThat(getField(found, "enviado")).isEqualTo(true);
        assertThat(getField(found, "especial")).isEqualTo(false);
        assertThat(getField(found, "bloquear")).isEqualTo(true);
        assertThat(getField(found, "cliint")).isEqualTo(false);
        assertThat(getField(found, "inpararan")).isEqualTo(true);
        assertThat(getField(found, "punver")).isEqualTo(false);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object getField(Object target, String name) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
}
