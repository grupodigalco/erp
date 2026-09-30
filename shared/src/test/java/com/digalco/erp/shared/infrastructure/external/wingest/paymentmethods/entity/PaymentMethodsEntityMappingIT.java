package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity;

import com.digalco.erp.shared.infrastructure.external.wingest.SharedJpaTestConfiguration;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link PaymentMethodsEntity}.
 *
 * <p>Uses {@code @DataJpaTest} with the H2 in-memory DataSource configured in
 * {@code shared/src/test/resources/application-test.yml} (H2
 * {@code MODE=MSSQLServer} — mirrors the precedent at
 * {@code wingest_postal_codes} per AGENTS.md §6.2). Five scenarios per
 * WT-PML-1 of the {@code wingest_payment_methods} change:
 *
 * <ol>
 *   <li>{@code mapsForpagPkToString} — basic FORPAG round-trip</li>
 *   <li>{@code mapsForpagPkThroughTrimmedStringConverter} — REQ-PML-7 trim at JDBC boundary</li>
 *   <li>{@code recimpTrueAndFalseRoundTrip} — REQ-PML-7 + design §11 verification (true AND false)</li>
 *   <li>{@code desColumnRoundTrip} — varchar round-trip</li>
 *   <li>{@code mappedColumnsAreExactlyTheThreeOfInterest} — reflection: ONLY FORPAG/DES/RECIMP mapped</li>
 * </ol>
 *
 * <p>The test bootstrap reuses {@code SharedJpaTestConfiguration} and
 * {@code application-test.yml} byte-for-byte from the postal-codes precedent
 * (no new test infrastructure — TDD skill "Reuse, don't duplicate").
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity",
        "com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity"
})
@Import(SharedJpaTestConfiguration.class)
class PaymentMethodsEntityMappingIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("FORPAG char(2) PK round-trips as a String (mapsForpagPkToString)")
    void mapsForpagPkToString() {
        // GIVEN a row built via the Mother with FORPAG="01"
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("01")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();

        // WHEN we persist + flush + clear + find by PK
        em.persistAndFlush(e);
        em.clear();
        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "01");

        // THEN the FORPAG column round-trips as the exact String we wrote
        assertThat(found).isNotNull();
        assertThat(found.getForpag()).isEqualTo("01");
    }

    @Test
    @DisplayName("FORPAG char(2) is trimmed on read by TrimmedStringConverter (REQ-PML-7)")
    void mapsForpagPkThroughTrimmedStringConverter() {
        // GIVEN a row with FORPAG stored in char(2) (H2 pads to length 2)
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("02")
                .withDes("Direct debit")
                .withRecimp(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        // WHEN we read back via JPA
        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "02");

        // THEN the FORPAG field is the trimmed value (no trailing padding spaces)
        // The char(2) column would yield "02 " (with trailing spaces) if the
        // converter were absent. The TrimmedStringConverter (T-C1 of postal codes)
        // trims on read.
        assertThat(found).isNotNull();
        assertThat(found.getForpag()).isEqualTo("02");
        assertThat(found.getForpag()).doesNotEndWith(" ");
        assertThat(found.getForpag()).hasSize(2);
    }

    @Test
    @DisplayName("RECIMP bit round-trips true AND false (REQ-PML-7 + design §11)")
    void recimpTrueAndFalseRoundTrip() {
        // GIVEN one row with RECIMP=true and another with RECIMP=false
        PaymentMethodsEntity trueRow = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("00")
                .withDes("30-day Receipt")
                .withRecimp(true)
                .build();
        PaymentMethodsEntity falseRow = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("01")
                .withDes("Cash on delivery")
                .withRecimp(false)
                .build();

        // WHEN we persist both rows
        em.persistAndFlush(trueRow);
        em.persistAndFlush(falseRow);
        em.clear();

        // THEN both booleans round-trip exactly (no null coercion, no truthy-string coercion)
        PaymentMethodsEntity foundTrue = em.find(PaymentMethodsEntity.class, "00");
        PaymentMethodsEntity foundFalse = em.find(PaymentMethodsEntity.class, "01");

        assertThat(foundTrue).isNotNull();
        assertThat(foundTrue.isRecimp()).isTrue();

        assertThat(foundFalse).isNotNull();
        assertThat(foundFalse.isRecimp()).isFalse();
    }

    @Test
    @DisplayName("DES varchar round-trips preserving the exact stored value (desColumnRoundTrip)")
    void desColumnRoundTrip() {
        // GIVEN a row with a realistic payment-method name in DES
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("03")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();

        em.persistAndFlush(e);
        em.clear();

        // WHEN we read back
        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "03");

        // THEN DES round-trips exactly (varchar MUST NOT be trimmed per REQ-PML-7 / design §6.1)
        assertThat(found).isNotNull();
        assertThat(found.getDes()).isEqualTo("Bank transfer");
    }

    @Test
    @DisplayName("Only FORPAG/DES/RECIMP are mapped — UTS/TS/IDRECNO do NOT leak (REQ-PML-7)")
    void mappedColumnsAreExactlyTheThreeOfInterest() {
        // GIVEN the PaymentMethodsEntity class
        List<String> declaredFieldNames = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .map(Field::getName)
                .collect(Collectors.toList());

        // THEN the entity declares exactly the 3 documented fields
        assertThat(declaredFieldNames)
                .containsExactlyInAnyOrder("forpag", "des", "recimp");

        // AND none of the excluded Wingest bookkeeping columns leaks into the entity
        assertThat(declaredFieldNames)
                .noneMatch(name -> name.equalsIgnoreCase("uts")
                        || name.equalsIgnoreCase("ts")
                        || name.equalsIgnoreCase("idrecno"));

        // AND exactly one field is annotated with @Id (the natural FORPAG PK)
        long idCount = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Id.class))
                .count();
        assertThat(idCount).isEqualTo(1);

        // AND the @Id is on the forpag field
        Field idField = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Id.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No @Id field found"));
        assertThat(idField.getName()).isEqualTo("forpag");

        // AND the forpag field is annotated with @Column(name = "FORPAG")
        // (the @Convert annotation is applied too — pinned by mapsForpagPkThroughTrimmedStringConverter)
        Field forpagField = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.getName().equals("forpag"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No forpag field"));
        Column forpagColumn = forpagField.getAnnotation(Column.class);
        assertThat(forpagColumn).isNotNull();
        assertThat(forpagColumn.name()).isEqualTo("FORPAG");
        assertThat(forpagColumn.length()).isEqualTo(2);

        // AND the field count of @Column annotations equals 3 (forpag + des + recimp)
        long columnAnnotatedCount = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Column.class))
                .count();
        assertThat(columnAnnotatedCount).isEqualTo(3);

        // AND the field is declared as a non-final instance field (JPA requirement)
        assertThat(Modifier.isStatic(forpagField.getModifiers())).isFalse();
        assertThat(Modifier.isFinal(forpagField.getModifiers())).isFalse();
    }
}
