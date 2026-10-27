package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository")
@Import(SharedJpaTestConfiguration.class)
class PaymentMethodsEntityMappingIT extends AbstractMssqlIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("FORPAG char(2) PK round-trips as a String (mapsForpagPkToString)")
    void mapsForpagPkToString() {
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("01")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();

        em.persistAndFlush(e);
        em.clear();
        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "01");

        assertThat(found).isNotNull();
        assertThat(found.getForpag()).isEqualTo("01");
    }

    @Test
    @DisplayName("FORPAG char(2) is trimmed on read by TrimmedStringConverter (REQ-PML-7)")
    void mapsForpagPkThroughTrimmedStringConverter() {
        // The Wingest DDL uses char(2) columns, which pad on read; without the
        // converter the value could come back as "02 " with trailing spaces.
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("02")
                .withDes("Direct debit")
                .withRecimp(true)
                .build();

        em.persistAndFlush(e);
        em.clear();

        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "02");

        assertThat(found).isNotNull();
        assertThat(found.getForpag()).isEqualTo("02");
        assertThat(found.getForpag()).doesNotEndWith(" ");
        assertThat(found.getForpag()).hasSize(2);
    }

    @Test
    @DisplayName("RECIMP bit round-trips true AND false (REQ-PML-7 + design §11)")
    void recalculatePaymentsTrueAndFalseRoundTrip() {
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

        em.persistAndFlush(trueRow);
        em.persistAndFlush(falseRow);
        em.clear();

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
        PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("03")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();

        em.persistAndFlush(e);
        em.clear();

        PaymentMethodsEntity found = em.find(PaymentMethodsEntity.class, "03");

        // varchar MUST NOT be trimmed per REQ-PML-7 / design §6.1.
        assertThat(found).isNotNull();
        assertThat(found.getDes()).isEqualTo("Bank transfer");
    }

    @Test
    @DisplayName("Only FORPAG/DES/RECIMP are mapped — UTS/TS/IDRECNO do NOT leak (REQ-PML-7)")
    void mappedColumnsAreExactlyTheThreeOfInterest() {
        List<String> declaredFieldNames = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .map(Field::getName)
                .collect(Collectors.toList());

        assertThat(declaredFieldNames)
                .containsExactlyInAnyOrder("forpag", "des", "recimp");

        assertThat(declaredFieldNames)
                .noneMatch(name -> name.equalsIgnoreCase("uts")
                        || name.equalsIgnoreCase("ts")
                        || name.equalsIgnoreCase("idrecno"));

        long idCount = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Id.class))
                .count();
        assertThat(idCount).isEqualTo(1);

        Field idField = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Id.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No @Id field found"));
        assertThat(idField.getName()).isEqualTo("forpag");

        Field forpagField = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.getName().equals("forpag"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No forpag field"));
        Column forpagColumn = forpagField.getAnnotation(Column.class);
        assertThat(forpagColumn).isNotNull();
        assertThat(forpagColumn.name()).isEqualTo("FORPAG");
        assertThat(forpagColumn.length()).isEqualTo(2);

        long columnAnnotatedCount = Arrays.stream(PaymentMethodsEntity.class.getDeclaredFields())
                .filter(f -> f.isAnnotationPresent(Column.class))
                .count();
        assertThat(columnAnnotatedCount).isEqualTo(3);

        // JPA requires a non-final instance field for the @Id.
        assertThat(Modifier.isStatic(forpagField.getModifiers())).isFalse();
        assertThat(Modifier.isFinal(forpagField.getModifiers())).isFalse();
    }
}