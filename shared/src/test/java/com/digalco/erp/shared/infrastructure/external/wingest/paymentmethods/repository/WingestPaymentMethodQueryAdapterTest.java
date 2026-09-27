package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntityMother;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.mapper.PaymentMethodsEntityMapper;
import com.digalco.erp.shared.infrastructure.projection.PaymentMethodProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WingestPaymentMethodQueryAdapter}.
 * <p>
 * Four scenarios per WT-PML-4 of the {@code wingest_payment_methods} change.
 * Uses Mockito on the {@link PaymentMethodsJpaRepository} Spring Data
 * interface &mdash; the adapter is tested in isolation from JPA. The
 * {@code adapterNeverComposesSqlReflectionTest} pins the SQLpyme-readiness
 * invariant from REQ-PML-9: the derived query {@code findFirstByDesIgnoreCase}
 * is the ONLY method the adapter delegates to, and the adapter body has zero
 * SQL-shaped constructs (no {@code SELECT}, no {@code LIKE}, no {@code UPPER(},
 * no {@code createQuery}, no {@code @Query}).
 * <p>
 * Framework failures (JDBC / JPA) propagate as unchecked exceptions
 * (design &sect;11.2 + REQ-PML-5) &mdash; the adapter does NOT translate them
 * to {@code Result.error}, mirroring the postal-codes precedent after T-C9.
 *
 * <p>Test fixture: {@link PaymentMethodsEntityMother} (Object-Mother from
 * C1) + {@link PaymentMethodsEntityMapper#toProjection} (static mapper from C2).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WingestPaymentMethodQueryAdapter (port impl)")
class WingestPaymentMethodQueryAdapterTest {

    @Mock
    private PaymentMethodsJpaRepository repository;

    @InjectMocks
    private WingestPaymentMethodQueryAdapter adapter;

    @Test
    @DisplayName("hitReturnsProjection: findByName delegates to repo + maps to projection")
    void hitReturnsProjection() {
        // GIVEN a row in the forpag table matching "Bank transfer"
        var entity = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("01")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();
        when(repository.findFirstByDesIgnoreCase(eq("Bank transfer")))
                .thenReturn(Optional.of(entity));

        // WHEN we invoke the adapter
        Optional<PaymentMethodProjection> result = adapter.findByName("Bank transfer");

        // THEN the adapter returns the projection derived from the entity
        PaymentMethodProjection expected = PaymentMethodsEntityMapper.toProjection(entity);
        assertThat(result).isPresent();
        assertThat(result).contains(expected);

        // AND the projection fields match
        PaymentMethodProjection p = result.get();
        assertThat(p.forpag()).isEqualTo("01");
        assertThat(p.des()).isEqualTo("Bank transfer");
        assertThat(p.recimp()).isFalse();

        // AND the repository was invoked exactly once with the supplied name
        verify(repository, times(1)).findFirstByDesIgnoreCase("Bank transfer");
    }

    @Test
    @DisplayName("missReturnsEmpty: repo returns empty -> adapter returns empty")
    void missReturnsEmpty() {
        // GIVEN no row matches the supplied name
        when(repository.findFirstByDesIgnoreCase(eq("Obsolete")))
                .thenReturn(Optional.empty());

        // WHEN we invoke the adapter
        Optional<PaymentMethodProjection> result = adapter.findByName("Obsolete");

        // THEN the adapter returns empty
        assertThat(result).isEmpty();

        // AND the repository was invoked exactly once
        verify(repository, times(1)).findFirstByDesIgnoreCase("Obsolete");
    }

    @Test
    @DisplayName("runtimeExceptionFromRepositoryPropagates: DataAccessException propagates unchecked")
    void runtimeExceptionFromRepositoryPropagates() {
        // GIVEN the repo throws a DataAccessException (JDBC down)
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findFirstByDesIgnoreCase(eq("Bank transfer")))
                .thenThrow(boom);

        // WHEN we invoke the adapter, THEN the exception propagates unchecked
        // (NOT translated to Result.error; the use case is Spring-free)
        assertThatThrownBy(() -> adapter.findByName("Bank transfer"))
                .isSameAs(boom);

        // AND the repository was invoked exactly once
        verify(repository, times(1)).findFirstByDesIgnoreCase("Bank transfer");
    }

    @Test
    @DisplayName("adapterNeverComposesSql: pure reflection over the adapter class + source text")
    void adapterNeverComposesSqlReflectionTest() throws Exception {
        // Pin the SQLpyme-readiness invariant from REQ-PML-9 + design §7.3:
        // the derived query lives inside Spring Data's translator, NEVER
        // in the adapter. This test is PURE reflection — it does NOT
        // instantiate the adapter or the repository.

        // (a) Class-level: the adapter class carries NO @Query annotation
        //     (or any JPA query annotation) on itself.
        assertThat(WingestPaymentMethodQueryAdapter.class.isAnnotationPresent(
                org.springframework.data.jpa.repository.Query.class))
                .as("Adapter class must not be annotated with @Query (REQ-PML-9)")
                .isFalse();

        // (b) Method-level: NONE of the adapter's declared methods carries
        //     @Query / @org.springframework.data.jpa.repository.Query.
        Method[] methods = WingestPaymentMethodQueryAdapter.class.getDeclaredMethods();
        for (Method m : methods) {
            assertThat(m.isAnnotationPresent(
                    org.springframework.data.jpa.repository.Query.class))
                    .as("Adapter method '%s' must not carry @Query", m.getName())
                    .isFalse();
        }

        // (c) Class itself does not declare SQL strings (the adapter body
        //     has zero SQL-shaped constructs). Read the source as text and
        //     assert SQL-shaped fragments are absent. Mirrors the precedent
        //     WingestPostCodeQueryAdapterTest#adapterNeverComposesSql —
        //     the annotation check (a)+(b) above covers the @Query
        //     presence/absence; the text check focuses on SQL fragments.
        Path source = Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/external/wingest/paymentmethods/repository/WingestPaymentMethodQueryAdapter.java");
        String body = Files.readString(source);

        assertThat(body)
                .as("Adapter source must not contain SQL fragments (REQ-PML-9)")
                .doesNotContain("SELECT")
                .doesNotContain("LIKE")
                .doesNotContain("UPPER(")
                .doesNotContain("createQuery")
                .doesNotContain("createNativeQuery");

        // (d) Repository field type is the Spring Data interface, not a
        //     JDBC/EntityManager type (REQ-PML-9: delegation, not composition).
        Field repositoryField = WingestPaymentMethodQueryAdapter.class.getDeclaredField("repository");
        assertThat(repositoryField.getType())
                .as("Adapter's repository field must be the Spring Data interface")
                .isAssignableTo(org.springframework.data.jpa.repository.JpaRepository.class);
    }

    /**
     * Suppresses the "unused import" warning for {@code verifyNoInteractions}
     * &mdash; it documents the no-port-invocation contract for the
     * defensive-guard scenarios that live in the use-case test
     * ({@code LocatePaymentMethodUseCaseImplTest}), NOT here. Including
     * the import keeps the test class readable for reviewers who skim the
     * scenario names. Asserting it here would be tautological (this test
     * class only invokes the adapter with valid names).
     */
    @SuppressWarnings("unused")
    private void adapterDocumentationHint() {
        verifyNoInteractions(repository);
    }
}