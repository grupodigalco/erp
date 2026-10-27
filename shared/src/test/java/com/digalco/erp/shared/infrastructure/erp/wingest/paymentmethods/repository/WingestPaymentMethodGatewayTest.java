package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntityMother;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper.PaymentMethodsEntityMapper;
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

@ExtendWith(MockitoExtension.class)
@DisplayName("WingestPaymentMethodGateway (port impl)")
class WingestPaymentMethodGatewayTest {

    @Mock
    private PaymentMethodsJpaRepository repository;

    @InjectMocks
    private WingestPaymentMethodGateway adapter;

    @Test
    @DisplayName("hitReturnsProjection: findByName delegates to repo + maps to projection")
    void hitReturnsProjection() {
        var entity = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("01")
                .withDes("Bank transfer")
                .withRecimp(false)
                .build();
        when(repository.findFirstByDesIgnoreCase(eq("Bank transfer")))
                .thenReturn(Optional.of(entity));

        Optional<PaymentMethodProjection> result = adapter.findByName("Bank transfer");

        PaymentMethodProjection expected = PaymentMethodsEntityMapper.toProjection(entity);
        assertThat(result).isPresent();
        assertThat(result).contains(expected);

        PaymentMethodProjection p = result.get();
        assertThat(p.paymentMethodCode()).isEqualTo("01");
        assertThat(p.description()).isEqualTo("Bank transfer");
        assertThat(p.recalculatePayments()).isFalse();

        verify(repository, times(1)).findFirstByDesIgnoreCase("Bank transfer");
    }

    @Test
    @DisplayName("missReturnsEmpty: repo returns empty -> adapter returns empty")
    void missReturnsEmpty() {
        when(repository.findFirstByDesIgnoreCase(eq("Obsolete")))
                .thenReturn(Optional.empty());

        Optional<PaymentMethodProjection> result = adapter.findByName("Obsolete");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findFirstByDesIgnoreCase("Obsolete");
    }

    @Test
    @DisplayName("runtimeExceptionFromRepositoryPropagates: DataAccessException propagates unchecked")
    void runtimeExceptionFromRepositoryPropagates() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findFirstByDesIgnoreCase(eq("Bank transfer")))
                .thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByName("Bank transfer"))
                .isSameAs(boom);

        verify(repository, times(1)).findFirstByDesIgnoreCase("Bank transfer");
    }

    @Test
    @DisplayName("adapterNeverComposesSql: pure reflection over the adapter class + source text")
    void adapterNeverComposesSqlReflectionTest() throws Exception {
        // Pin the SQLpyme-readiness invariant from REQ-PML-9: the adapter is a
        // pure delegation to Spring Data's derived query translator, NEVER a
        // composer of SQL fragments.
        assertThat(WingestPaymentMethodGateway.class.isAnnotationPresent(
                org.springframework.data.jpa.repository.Query.class))
                .as("Adapter class must not be annotated with @Query (REQ-PML-9)")
                .isFalse();

        Method[] methods = WingestPaymentMethodGateway.class.getDeclaredMethods();
        for (Method m : methods) {
            assertThat(m.isAnnotationPresent(
                    org.springframework.data.jpa.repository.Query.class))
                    .as("Adapter method '%s' must not carry @Query", m.getName())
                    .isFalse();
        }

        Path source = Path.of(
                "src/main/java/com/digalco/erp/shared/infrastructure/erp/wingest/paymentmethods/repository/WingestPaymentMethodGateway.java");
        String body = Files.readString(source);

        assertThat(body)
                .as("Adapter source must not contain SQL fragments (REQ-PML-9)")
                .doesNotContain("SELECT")
                .doesNotContain("LIKE")
                .doesNotContain("UPPER(")
                .doesNotContain("createQuery")
                .doesNotContain("createNativeQuery");

        Field repositoryField = WingestPaymentMethodGateway.class.getDeclaredField("repository");
        assertThat(repositoryField.getType())
                .as("Adapter's repository field must be the Spring Data interface")
                .isAssignableTo(org.springframework.data.jpa.repository.JpaRepository.class);
    }

    @SuppressWarnings("unused")
    private void adapterDocumentationHint() {
        verifyNoInteractions(repository);
    }
}