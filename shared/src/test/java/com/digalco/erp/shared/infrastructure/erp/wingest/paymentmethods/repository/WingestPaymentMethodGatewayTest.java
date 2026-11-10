package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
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
import java.util.List;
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
        when(repository.findAllByTrimmedDesIgnoreCase(eq("Bank transfer")))
                .thenReturn(List.of(entity));

        Optional<PaymentMethodProjection> result = adapter.findByName("Bank transfer");

        PaymentMethodProjection expected = PaymentMethodsEntityMapper.toProjection(entity);
        assertThat(result).isPresent();
        assertThat(result).contains(expected);

        PaymentMethodProjection p = result.get();
        assertThat(p.paymentMethodCode()).isEqualTo("01");
        assertThat(p.description()).isEqualTo("Bank transfer");
        assertThat(p.recalculatePayments()).isFalse();

        verify(repository, times(1)).findAllByTrimmedDesIgnoreCase("Bank transfer");
    }

    @Test
    @DisplayName("missReturnsEmpty: repo returns empty -> adapter returns empty")
    void missReturnsEmpty() {
        when(repository.findAllByTrimmedDesIgnoreCase(eq("Obsolete")))
                .thenReturn(List.of());

        Optional<PaymentMethodProjection> result = adapter.findByName("Obsolete");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findAllByTrimmedDesIgnoreCase("Obsolete");
    }

    @Test
    @DisplayName("findByCode hit returns the projection of the row with that primary key")
    void findByCode_hit_returnsProjection() {
        var entity = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                .withForpag("00")
                .withDes("Recibo 30 días")
                .withRecimp(true)
                .build();
        when(repository.findById(eq("00"))).thenReturn(Optional.of(entity));

        Optional<PaymentMethodProjection> result = adapter.findByCode("00");

        assertThat(result).isPresent();
        PaymentMethodProjection p = result.get();
        assertThat(p.paymentMethodCode()).isEqualTo("00");
        assertThat(p.description()).isEqualTo("Recibo 30 días");
        assertThat(p.recalculatePayments()).isTrue();

        verify(repository, times(1)).findById("00");
    }

    @Test
    @DisplayName("findByCode trims the requested code before the primary-key lookup")
    void findByCode_trims_the_requested_code() {
        when(repository.findById(eq("00"))).thenReturn(Optional.empty());

        Optional<PaymentMethodProjection> result = adapter.findByCode("  00  ");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findById("00");
    }

    @Test
    @DisplayName("findByCode miss returns empty when no row carries that code")
    void findByCode_miss_returnsEmpty() {
        when(repository.findById(eq("99"))).thenReturn(Optional.empty());

        Optional<PaymentMethodProjection> result = adapter.findByCode("99");

        assertThat(result).isEmpty();

        verify(repository, times(1)).findById("99");
    }

    @Test
    @DisplayName("findByCode with a null code returns empty without touching the repository")
    void findByCode_nullCode_returnsEmpty_withoutRepositoryCall() {
        Optional<PaymentMethodProjection> result = adapter.findByCode(null);

        assertThat(result).isEmpty();

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("findByCode with a blank code returns empty without touching the repository")
    void findByCode_blankCode_returnsEmpty_withoutRepositoryCall() {
        Optional<PaymentMethodProjection> result = adapter.findByCode("   ");

        assertThat(result).isEmpty();

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("findByCode translates a repository failure into a TechnicalFailureException")
    void findByCode_dataAccessFailure_becomesTechnicalFailure() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findById(eq("00"))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByCode("00"))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");

        verify(repository, times(1)).findById("00");
    }

    @Test
    @DisplayName("findByName translates a repository failure into a TechnicalFailureException")
    void findByName_dataAccessFailure_becomesTechnicalFailure() {
        DataAccessException boom = new DataAccessResourceFailureException("connection refused");
        when(repository.findAllByTrimmedDesIgnoreCase(eq("Bank transfer")))
                .thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByName("Bank transfer"))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");

        verify(repository, times(1)).findAllByTrimmedDesIgnoreCase("Bank transfer");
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