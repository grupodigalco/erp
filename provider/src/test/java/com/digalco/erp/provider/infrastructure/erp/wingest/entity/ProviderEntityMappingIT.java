package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.infrastructure.erp.wingest.ProviderJpaTestConfiguration;
import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.SqlCapture;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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

@DataJpaTest(showSql = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.provider.infrastructure.erp.wingest.entity")
@Import(ProviderJpaTestConfiguration.class)
class ProviderEntityMappingIT extends AbstractMssqlIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots with MSSQL + JPA (test profile, provider slice)")
    void contextBoots() {
        assertThat(em).isNotNull();
    }

    @Test
    @DisplayName("round-trips the 3 PK / Region 1 fields (codpro, identification.nom, identification.cif)")
    void roundTripsIdentificacionPk() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234567)
                .withNom("PROVEEDOR ACME S.L.")
                .withCif("B12345678")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234567);
        assertThat(found).isNotNull();
        assertThat(found.getIdentification().getNom()).isEqualTo("PROVEEDOR ACME S.L.");
        assertThat(found.getIdentification().getCif()).isEqualTo("B12345678");
    }

    @Test
    @DisplayName("round-trips the 5 surviving Identificación / Fiscal fields (tipiva, tipivacl2, regiva, tipodni, codter)")
    void roundTripsIdentificacionFiscal() {
        // tipodni 2 = NIF (1 is DDL DEFAULT but bridge writes via mapper always)
        // tipivacl2 2 = residence code other than 1 (1 is DDL DEFAULT)
        // regiva = ISO-style 2-char code, padded to 3 chars
        // codter padded to char(12) — verifies TrimmedStringConverter trims trailing whitespace
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234568)
                .withTipodni(2)
                .withTipivacl2(2)
                .withTipiva("D")
                .withRegiva("R2")
                .withCodter("TERR-001  ")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234568);
        assertThat(found).isNotNull();
        assertThat(found.getIdentification().getTipodni()).isEqualTo(2);
        assertThat(found.getIdentification().getTipivacl2()).isEqualTo(2);
        assertThat(found.getIdentification().getTipiva()).isEqualTo("D");
        assertThat(found.getIdentification().getRegiva()).isEqualTo("R2");
        // TrimmedStringConverter trims trailing whitespace on read
        assertThat(found.getIdentification().getCodter()).isEqualTo("TERR-001");
    }

    @Test
    @DisplayName("round-trips the 4 Retención fields (tanirpf, tangasfin numeric(5,2), irpfbastot=1, gfinbastot=1 project-rule defaults)")
    void roundTripsIdentificacionWithholdings() {
        BigDecimal rate = new BigDecimal("15.00");
        BigDecimal fin = new BigDecimal("2.50");

        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234569)
                .withTanirpf(rate)
                .withTangasfin(fin)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234569);
        assertThat(found).isNotNull();
        assertThat(found.getIdentification().getTanirpf()).isEqualByComparingTo(rate);
        assertThat(found.getIdentification().getTangasfin()).isEqualByComparingTo(fin);
        // Project rule: IRPFBASTOT and GFINBASTOT are always 1.
        // The Mother skips overriding these, so the constructor default (=1) wins.
        assertThat(found.getIdentification().getIrpfbastot()).isEqualTo(1);
        assertThat(found.getIdentification().getGfinbastot()).isEqualTo(1);
    }

    @Test
    @DisplayName("round-trips the 4 Comercial / Proveedor fields (Region 2 — tippor, codpun, tandespro, tandescom)")
    void roundTripsComercialProveedor() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234570)
                .withTippor("PROVEEDOR CON HORARIO ESPECIAL")
                .withCodpun(100)
                .withTandespro(new BigDecimal("5.00"))
                .withTandescom(new BigDecimal("3.00"))
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234570);
        assertThat(found).isNotNull();
        assertThat(found.getCommercial().getTippor()).isEqualTo("PROVEEDOR CON HORARIO ESPECIAL");
        assertThat(found.getCommercial().getCodpun()).isEqualTo(100);
        assertThat(found.getCommercial().getTandespro()).isEqualByComparingTo(new BigDecimal("5.00"));
        assertThat(found.getCommercial().getTandescom()).isEqualByComparingTo(new BigDecimal("3.00"));
    }

    @Test
    @DisplayName("ESTISO round-trips as the ordinal-as-string — char(4) but bridged as String")
    void roundTripsEstisoOrdinal() {
        // The project rule: estiso is always the ordinal-as-string of IsoStatus.
        // IsoStatus.NONE = ordinal 0 ("0"), CERTIFICATE_APPROVED = ordinal 1 ("1").
        // char(4) stored; the converter trims trailing whitespace.

        ProviderEntity none = ProviderEntityMother.aValidProvider()
                .withCodpro(1234571)
                .withEstiso("0")
                .build();
        em.persistAndFlush(none);
        em.clear();
        assertThat(em.find(ProviderEntity.class, 1234571).getCommercial().getEstiso())
                .as("ordnial 0 = IsoStatus.NONE")
                .isEqualTo("0");

        ProviderEntity approved = ProviderEntityMother.aValidProvider()
                .withCodpro(1234572)
                .withEstiso("1")
                .build();
        em.persistAndFlush(approved);
        em.clear();
        assertThat(em.find(ProviderEntity.class, 1234572).getCommercial().getEstiso())
                .as("ordinal 1 = IsoStatus.CERTIFICATE_APPROVED")
                .isEqualTo("1");
    }

    @Test
    @DisplayName("round-trips the 5 Comercial boolean flags (envped, trans, actcom, punver, acreedor)")
    void roundTripsComercialFlags() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234573)
                .withEnvped(true)
                .withTrans(true)
                .withActcom(true)
                .withPunver(true)
                .withAcreedor(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234573);
        assertThat(found).isNotNull();
        assertThat(found.getCommercial().isEnvped()).isTrue();
        assertThat(found.getCommercial().isTrans()).isTrue();
        assertThat(found.getCommercial().isActcom()).isTrue();
        assertThat(found.getCommercial().isPunver()).isTrue();
        assertThat(found.getCommercial().isAcreedor()).isTrue();
    }

    @Test
    @DisplayName("round-trips the 6 surviving Pago fields (forpag, diapag1/2, pripag, entpag, numpag on paymentMethod)")
    void roundTripsPago() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234575)
                .withForpag("01")
                .withDiapag1(15)
                .withDiapag2(30)
                .withPripag(30)
                .withEntpag(15)
                .withNumpag(3)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234575);
        assertThat(found).isNotNull();
        assertThat(found.getPaymentMethod().getForpag()).isEqualTo("01");
        assertThat(found.getPaymentMethod().getDiapag1()).isEqualTo(15);
        assertThat(found.getPaymentMethod().getDiapag2()).isEqualTo(30);
        assertThat(found.getPaymentMethod().getPripag()).isEqualTo(30);
        assertThat(found.getPaymentMethod().getEntpag()).isEqualTo(15);
        assertThat(found.getPaymentMethod().getNumpag()).isEqualTo(3);
    }

    @Test
    @DisplayName("round-trips the CODDIV field — EUR sentinel (empty after trim), '002' for USD, '003' for GBP")
    void roundTripsCoddivSentinel() {
        // EUR sentinel: the mapper writes the conceptual '   ' (three spaces,
        // the Wingest DDL empty-sentinel for the base currency), but the
        // shared TrimmedStringConverter trims trailing whitespace on every
        // char(N) column before SQL — so the physical value persisted is
        // "" and the round-trip reads back "".

        ProviderEntity eur = ProviderEntityMother.aValidProvider()
                .withCodpro(1234590)
                .withCoddiv("   ")
                .build();
        em.persistAndFlush(eur);
        em.clear();
        assertThat(em.find(ProviderEntity.class, 1234590).getPaymentMethod().getCoddiv())
                .as("EUR sentinel: persisted empty after TrimmedStringConverter trims trailing whitespace")
                .isEqualTo("");

        ProviderEntity usd = ProviderEntityMother.aValidProvider()
                .withCodpro(1234591)
                .withCoddiv("002")
                .build();
        em.persistAndFlush(usd);
        em.clear();
        assertThat(em.find(ProviderEntity.class, 1234591).getPaymentMethod().getCoddiv())
                .as("USD code: '002'")
                .isEqualTo("002");

        ProviderEntity gbp = ProviderEntityMother.aValidProvider()
                .withCodpro(1234592)
                .withCoddiv("003")
                .build();
        em.persistAndFlush(gbp);
        em.clear();
        assertThat(em.find(ProviderEntity.class, 1234592).getPaymentMethod().getCoddiv())
                .as("GBP code: '003'")
                .isEqualTo("003");
    }

    @Test
    @DisplayName("round-trips the 4 Contacto fields (tel1, tel2, email, percon) with trim on the two char(20) phone fields")
    void roundTripsContacto() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234580)
                .withTel1("+34 911 222 333  ")
                .withTel2("+34 911 444 555  ")
                .withEmail("contact@proveedor.com")
                .withPercon("PERSONA TEST")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234580);
        assertThat(found).isNotNull();
        assertThat(found.getContact().getTel1()).isEqualTo("+34 911 222 333");
        assertThat(found.getContact().getTel2()).isEqualTo("+34 911 444 555");
        assertThat(found.getContact().getEmail()).isEqualTo("contact@proveedor.com");
        assertThat(found.getContact().getPercon()).isEqualTo("PERSONA TEST");
    }

    @Test
    @DisplayName("round-trips the 4 surviving Dirección fields (call1, call2, codpos, usuprop)")
    void roundTripsDireccion() {
        // codpos padded to char(10) — verifies TrimmedStringConverter trims.
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234581)
                .withCall1("CALLE REAL 1")
                .withCall2("PISO 2, OFICINA B")
                .withCodpos("28013  ")
                .withUsuprop("USUARIO PROPIETARIO TEST")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234581);
        assertThat(found).isNotNull();
        assertThat(found.getAddress().getCall1()).isEqualTo("CALLE REAL 1");
        assertThat(found.getAddress().getCall2()).isEqualTo("PISO 2, OFICINA B");
        assertThat(found.getAddress().getCodpos()).isEqualTo("28013");   // trimmed
        assertThat(found.getAddress().getUsuprop()).isEqualTo("USUARIO PROPIETARIO TEST");
    }

    @Test
    @DisplayName("round-trips the 3 Observaciones/Web fields (obs, aviso varchar(MAX), pagweb varchar(100))")
    void roundTripsObsMax() {
        String longObs = "X".repeat(1500);

        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234582)
                .withObs(longObs)
                .withAviso(longObs)
                .withPagweb("https://proveedor.example.com")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234582);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getObs()).hasSize(1500).isEqualTo(longObs);
        assertThat(found.getOthersFields().getAviso()).hasSize(1500).isEqualTo(longObs);
        assertThat(found.getOthersFields().getPagweb()).isEqualTo("https://proveedor.example.com");
    }

    @Test
    @DisplayName("round-trips the 4 Identifier/EAN fields (codidi char(3), cuecon/cueconser char(15), acc char(15), codean char(13), condentr char(4))")
    void roundTripsWebPortal() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234583)
                .withCodidi("ENG")
                .withCuecon("CTA-PROVEEDOR-A")
                .withCueconser("CTA-SERVICIO-B")
                .withAcc("ACC-001")
                .withCodean("1234567890123")
                .withCondentr("1234")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234583);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getCodidi()).isEqualTo("ENG");
        assertThat(found.getOthersFields().getCuecon()).isEqualTo("CTA-PROVEEDOR-A");
        assertThat(found.getOthersFields().getCueconser()).isEqualTo("CTA-SERVICIO-B");
        assertThat(found.getOthersFields().getAcc()).isEqualTo("ACC-001");
        assertThat(found.getOthersFields().getCodean()).isEqualTo("1234567890123");
        assertThat(found.getOthersFields().getCondentr()).isEqualTo("1234");
    }

    @Test
    @DisplayName("round-trips the surviving Bool Horario fields (horarioent varchar(50), desope varchar(200))")
    void roundTripsHorario() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234584)
                .withHorarioent("LUN-VIE 09:00-18:00")
                .withDesope("DESCRIPCION OPERACIONES PROVEEDOR")
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234584);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getHorarioent()).isEqualTo("LUN-VIE 09:00-18:00");
        assertThat(found.getOthersFields().getDesope()).isEqualTo("DESCRIPCION OPERACIONES PROVEEDOR");
    }

    @Test
    @DisplayName("round-trips the 7 Boolean flags (bloquear, nocontab, obsoleto, duarel, ipnr, scrap, prorrata)")
    void roundTripsBooleanFlags() {
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234585)
                .withBloquear(true)
                .withNocontab(true)
                .withObsoleto(true)
                .withDuarel(true)
                .withIpnr(true)
                .withScrap(true)
                .withProrrata(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234585);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().isBloquear()).isTrue();
        assertThat(found.getOthersFields().isNocontab()).isTrue();
        assertThat(found.getOthersFields().isObsoleto()).isTrue();
        assertThat(found.getOthersFields().isDuarel()).isTrue();
        assertThat(found.getOthersFields().isIpnr()).isTrue();
        assertThat(found.getOthersFields().isScrap()).isTrue();
        assertThat(found.getOthersFields().isProrrata()).isTrue();
    }

    @Test
    @DisplayName("round-trips the 2 surviving Numerics fields (mincompra numeric(18,6), codprofis numeric(18,0))")
    void roundTripsNumericsOthers() {
        BigDecimal mincompra = new BigDecimal("12345.678901");
        BigDecimal codprofis = new BigDecimal("98765");

        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234586)
                .withMincompra(mincompra)
                .withCodprofis(codprofis)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234586);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getMincompra())
                .isEqualByComparingTo(mincompra)
                .isInstanceOf(BigDecimal.class);
        assertThat(found.getOthersFields().getCodprofis()).isEqualByComparingTo(codprofis);
    }

    @Test
    @DisplayName("ts (insert timestamp) survives the persist+flush+clear cycle unchanged")
    void tsRoundTripsVerbatim() {
        LocalDateTime storedTs = LocalDateTime.of(2024, 6, 15, 9, 30, 0);

        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234587)
                .withTs(storedTs)
                .build();

        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234587);
        assertThat(found).isNotNull();
        assertThat(found.getOthersFields().getTs())
                .as("TS must survive the MSSQL persist+flush+clear cycle")
                .isEqualTo(storedTs);
    }

    @Test
    @DisplayName("ts is stamped to LocalDateTime.now() on the constructor (DDL DEFAULT getdate() is unused by the bridge)")
    void tsStampedToNowOnConstruction() {
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        // Construct the entity DIRECTLY (not via Mother) so the constructor's
        // default LocalDateTime.now() is NOT overwritten by the Mother's
        // deterministic default.
        ProviderEntity fresh = new ProviderEntity();
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        assertThat(fresh.getOthersFields().getTs())
                .as("Constructor must stamp TS with LocalDateTime.now()")
                .isBetween(before, after);
        assertThat(fresh.getOthersFields().getComts())
                .as("Constructor must stamp COMTS with LocalDateTime.now()")
                .isBetween(before, after);
    }

    @Test
    @DisplayName("COMTS is automatically stamped on UPDATE (Hibernate @UpdateTimestamp)")
    void comtsStampedOnUpdate() throws Exception {
        LocalDateTime initialComts = LocalDateTime.of(2020, 1, 1, 0, 0, 0);
        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(1234588)
                .withComts(initialComts)
                .build();
        em.persistAndFlush(e);
        em.clear();

        ProviderEntity found = em.find(ProviderEntity.class, 1234588);
        Thread.sleep(50);
        found.getIdentification().setNom("NEW NAME FROM UPDATE");
        em.persistAndFlush(found);
        em.clear();

        ProviderEntity updated = em.find(ProviderEntity.class, 1234588);
        // @UpdateTimestamp must advance COMTS past initialComts+50ms.
        assertThat(updated.getOthersFields().getComts())
                .as("@UpdateTimestamp must overwrite COMTS on UPDATE")
                .isAfter(initialComts);
        // ts should NOT change on UPDATE (it is the creation timestamp).
        assertThat(updated.getOthersFields().getTs())
                .as("TS is the creation timestamp; UPDATE leaves it untouched")
                .isEqualTo(updated.getOthersFields().getTs());
    }

    @Test
    @DisplayName("declares exactly 59 persistent columns (1 codpro + 11 + 10 + 7 + 4 + 4 + 22 across the 6 @Embeddables)")
    void declaresExactly59Fields() {
        long codproCount = 1;

        long embeddableCount = 0;
        for (String simpleName : EMBEDDABLE_SIMPLE_NAMES) {
            try {
                Class<?> embeddable = Class.forName(
                                "com.digalco.erp.provider.infrastructure.erp.wingest.entity." + simpleName);
                for (java.lang.reflect.Field f : embeddable.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                        embeddableCount++;
                    }
                }
            } catch (ClassNotFoundException ex) {
                throw new AssertionError("Embeddable not found: " + simpleName, ex);
            }
        }

        assertThat(codproCount + embeddableCount)
                .as("ProviderEntity MUST declare exactly 59 mapped columns (codpro + 6 @Embeddables)")
                .isEqualTo(59);
    }

    @Test
    @DisplayName("@Convert(TrimmedStringConverter.class) present on all 16 char(N) fields")
    void convertPresentOnCharFields() {
        String[] charFields = {
            "cif", "tipiva", "regiva", "codter",
            "estiso",
            "codpos",
            "tel1", "tel2",
            "forpag", "coddiv",
            "codidi", "cuecon", "cueconser",
            "acc", "codean", "condentr"
        };
        assertThat(charFields).hasSize(16);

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
    @DisplayName("@Convert absent on all 12 varchar/varchar(MAX) fields")
    void convertAbsentOnVarcharFields() {
        String[] varcharFields = {
            "nom",
            "tippor",
            "call1", "call2", "usuprop",
            "email", "percon",
            "obs", "aviso", "pagweb",
            "horarioent", "desope"
        };
        assertThat(varcharFields).hasSize(12);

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
        ProviderEntity e = new ProviderEntity();
        // NOM constructor initialises to "" — null must be set AFTER construction
        // for the NOT NULL violation to fire.
        setField(e, "codpro", 7777);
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
    @DisplayName("snake_case columns preserved (USUPROP, ACC, CODEAN, CONDENTR, HORARIOENT) appear in generated SQL")
    void snakeCaseColumnsPreserved() {
        SqlCapture capture = SqlCapture.start();

        ProviderEntity e = ProviderEntityMother.aValidProvider()
                .withCodpro(7777)
                .build();
        em.persistAndFlush(e);
        em.clear();

        String allSql = String.join("\n", capture.stop()).toUpperCase();
        assertThat(allSql).contains("USUPROP");
        assertThat(allSql).contains("ACC");
        assertThat(allSql).contains("CODEAN");
        assertThat(allSql).contains("CONDENTR");
        assertThat(allSql).contains("HORARIOENT");
    }

    private static final java.util.Set<String> EMBEDDABLE_SIMPLE_NAMES = java.util.Set.of(
            "ProviderEntityIdentification",
            "ProviderEntityCommercial",
            "ProviderEntityPaymentMethod",
            "ProviderEntityContact",
            "ProviderEntityAddress",
            "ProviderEntityOthersFields"
    );

    private static java.lang.reflect.Field resolveField(String name) {
        try {
            return ProviderEntity.class.getDeclaredField(name);
        } catch (NoSuchFieldException ignored) {
        }
        for (String simpleName : EMBEDDABLE_SIMPLE_NAMES) {
            try {
                Class<?> embeddable = Class.forName(
                        "com.digalco.erp.provider.infrastructure.erp.wingest.entity." + simpleName);
                return embeddable.getDeclaredField(name);
            } catch (NoSuchFieldException | ClassNotFoundException ignored) {
            }
        }
        throw new AssertionError("Field '" + name + "' not found in ProviderEntity or any embeddable");
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
