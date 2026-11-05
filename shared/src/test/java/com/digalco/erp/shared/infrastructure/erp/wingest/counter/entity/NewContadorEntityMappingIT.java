package com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.shared.infrastructure.erp.wingest.testutil.SqlCapture;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Version;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity")
@Import(SharedJpaTestConfiguration.class)
class NewContadorEntityMappingIT extends AbstractMssqlIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("round-trips the composite key (CAN, EJE, ELEMENTO) plus NUMERO and MODIFICADOPOR")
    void roundTripsCompositeKeyAndPayload() {
        NewContadorEntityId id = new NewContadorEntityId("B", 2024, "NUMALBCLI");
        NewContadorEntity e = new NewContadorEntity(id, 42L, "datom");

        em.persistAndFlush(e);
        em.clear();

        NewContadorEntity found = em.find(NewContadorEntity.class, id);
        assertThat(found).isNotNull();
        assertThat(found.getId().getCan()).isEqualTo("B");
        assertThat(found.getId().getEje()).isEqualTo(2024);
        assertThat(found.getId().getElemento()).isEqualTo("NUMALBCLI");
        assertThat(found.getNumero()).isEqualTo(42L);
        assertThat(found.getModificadoPor()).isEqualTo("datom");
    }

    @Test
    @DisplayName("the composite key is the only identifier — CAN/EJE/ELEMENTO carry the expected column metadata")
    void compositeKeyIsTheOnlyIdentifier() throws Exception {
        Field idField = NewContadorEntity.class.getDeclaredField("id");
        assertThat(idField.isAnnotationPresent(EmbeddedId.class))
                .as("NewContadorEntity.id must carry @EmbeddedId")
                .isTrue();
        assertThat(Arrays.stream(NewContadorEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(jakarta.persistence.Id.class))
                .count())
                .as("a composite key entity must not declare a separate @Id field")
                .isZero();

        Field can = NewContadorEntityId.class.getDeclaredField("can");
        Column canColumn = can.getAnnotation(Column.class);
        assertThat(canColumn).isNotNull();
        assertThat(canColumn.name()).isEqualTo("CAN");
        assertThat(canColumn.length()).isEqualTo(2);
        assertThat(canColumn.nullable()).isFalse();
        assertThat(can.getAnnotation(Convert.class).converter())
                .isEqualTo(TrimmedStringConverter.class);

        Field eje = NewContadorEntityId.class.getDeclaredField("eje");
        Column ejeColumn = eje.getAnnotation(Column.class);
        assertThat(ejeColumn).isNotNull();
        assertThat(ejeColumn.name()).isEqualTo("EJE");
        assertThat(ejeColumn.nullable()).isFalse();
        assertThat(ejeColumn.precision()).isEqualTo(2);
        assertThat(ejeColumn.scale()).isEqualTo(0);

        Field elemento = NewContadorEntityId.class.getDeclaredField("elemento");
        Column elementoColumn = elemento.getAnnotation(Column.class);
        assertThat(elementoColumn).isNotNull();
        assertThat(elementoColumn.name()).isEqualTo("ELEMENTO");
        assertThat(elementoColumn.length()).isEqualTo(15);
        assertThat(elementoColumn.nullable()).isFalse();
        assertThat(elemento.getAnnotation(Convert.class).converter())
                .isEqualTo(TrimmedStringConverter.class);
    }

    @Test
    @DisplayName("the generated INSERT never writes IDRECNO, and the entity declares no uts column at all")
    void legacyIdentityColumnsAbsentFromGeneratedSql() {
        SqlCapture capture = SqlCapture.start();

        NewContadorEntity e = new NewContadorEntity(
                new NewContadorEntityId("B", 2024, "NUMALBCLI"), 42L, "datom");
        em.persistAndFlush(e);

        List<String> statements = capture.stop();
        String allSql = String.join("\n", statements);

        assertThat(allSql).contains("newcontador");

        String insertSql = statements.stream()
                .filter(statement -> statement.toLowerCase().contains("insert"))
                .collect(Collectors.joining("\n"));

        assertThat(insertSql)
                .as("the INSERT statement must have been captured")
                .isNotEmpty();
        assertThat(insertSql.toUpperCase())
                .as("IDRECNO is a legacy identity column — the bridge never writes it")
                .doesNotContain("IDRECNO");
        assertThat(insertSql.toLowerCase())
                .as("uts is a SQL Server rowversion column — the bridge never writes it")
                .doesNotContain("uts");

        assertThat(Arrays.stream(NewContadorEntity.class.getDeclaredFields())
                .map(Field::getName)
                .filter(name -> name.equalsIgnoreCase("uts")))
                .as("the rowversion column is managed by the database — JPA must not declare it")
                .isEmpty();
    }

    @Test
    @DisplayName("IDRECNO is marked non-insertable and non-updatable, and the entity declares no @Version")
    void idrecnoColumnIsReadOnlyAndNoVersionFieldExists() throws Exception {
        Field idrecno = NewContadorEntity.class.getDeclaredField("idrecno");
        Column idrecnoColumn = idrecno.getAnnotation(Column.class);
        assertThat(idrecnoColumn).isNotNull();
        assertThat(idrecnoColumn.name()).isEqualTo("IDRECNO");
        assertThat(idrecnoColumn.insertable()).isFalse();
        assertThat(idrecnoColumn.updatable()).isFalse();

        assertThat(Arrays.stream(NewContadorEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Version.class))
                .count())
                .as("@Version is forbidden in this codebase — the single-caller invariant replaces it")
                .isZero();
    }

    @Test
    @DisplayName("the note counter keys store the fiscal exercise in its two digit form")
    void noteCounterKeysStoreTheFiscalExerciseInItsTwoDigitForm() {
        assertThat(NewContadorEntityId.forSalesNote(2024).getEje())
                .as("the counter key carries the exercise the way Wingest stores it")
                .isEqualTo(24);
        assertThat(NewContadorEntityId.forPurchaseNote(2077).getEje()).isEqualTo(77);
        assertThat(NewContadorEntityId.forSalesNote(26).getEje())
                .as("an exercise that is already two digits is left untouched")
                .isEqualTo(26);
    }

    @ParameterizedTest(name = "{0} resolves to CAN={1}, EJE={2}, ELEMENTO={3}")
    @MethodSource("counterKeyFactories")
    @DisplayName("each static factory resolves to its expected CAN/EJE/ELEMENTO triple")
    void counterKeyFactoriesResolveExpectedTriples(
            String factory, String expectedCan, int expectedEje, String expectedElemento) {

        NewContadorEntityId id = switch (factory) {
            case "forSalesNote" -> NewContadorEntityId.forSalesNote(2024);
            case "forPurchaseNote" -> NewContadorEntityId.forPurchaseNote(2024);
            case "forCustomer" -> NewContadorEntityId.forCustomer();
            case "forProvider" -> NewContadorEntityId.forProvider();
            case "forSalesId" -> NewContadorEntityId.forSalesId();
            case "forPurchaseId" -> NewContadorEntityId.forPurchaseId();
            case "forShippingLineId" -> NewContadorEntityId.forShippingLineId();
            case "forRelatedAccount" -> NewContadorEntityId.forRelatedAccount();
            default -> throw new IllegalArgumentException("Unknown factory: " + factory);
        };

        assertThat(id.getCan()).isEqualTo(expectedCan);
        assertThat(id.getEje()).isEqualTo(expectedEje);
        assertThat(id.getElemento()).isEqualTo(expectedElemento);
    }

    static Stream<Arguments> counterKeyFactories() {
        return Stream.of(
                Arguments.of("forSalesNote", "B", 24, "NUMALBCLI"),
                Arguments.of("forPurchaseNote", "B", 24, "NUMALBPRO"),
                Arguments.of("forCustomer", "ZZ", 99, "CODCLI"),
                Arguments.of("forProvider", "ZZ", 99, "CODPRO"),
                Arguments.of("forSalesId", "ZZ", 99, "IDVENTA"),
                Arguments.of("forPurchaseId", "ZZ", 99, "IDCOMPRA"),
                Arguments.of("forShippingLineId", "ZZ", 99, "IDENVLIN"),
                Arguments.of("forRelatedAccount", "ZZ", 99, "ACUENREL"));
    }
}
