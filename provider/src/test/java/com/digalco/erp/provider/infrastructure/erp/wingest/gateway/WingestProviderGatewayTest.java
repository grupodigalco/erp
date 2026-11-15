package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestProviderGateway (persistence only — UPSERT + reload)")
class WingestProviderGatewayTest {

    private static final PostalCodeProjection ES_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PaymentMethodProjection PM_PROJECTION =
            new PaymentMethodProjection("00", "Recibo 30 días", false);

    private WingestProviderJpaRepository repository;
    private WingestProviderGateway gateway;

    @BeforeEach
    void setUp() {
        repository = mock(WingestProviderJpaRepository.class);
        gateway = new WingestProviderGateway(repository);

        when(repository.findById(anyInt())).thenReturn(Optional.empty());
    }

    @Nested
    @DisplayName("existsByCode (existence guard)")
    class ExistsByCode {

        @Test
        @DisplayName("row present → true")
        void existsByCodeRowPresent_returnsTrue() {
            when(repository.existsById(1234567)).thenReturn(true);

            boolean result = gateway.existsByCode(Code.create(1234567));

            assertThat(result).isTrue();
            verify(repository).existsById(1234567);
        }

        @Test
        @DisplayName("row missing → false")
        void existsByCodeRowMissing_returnsFalse() {
            when(repository.existsById(9999999)).thenReturn(false);

            boolean result = gateway.existsByCode(Code.create(9999999));

            assertThat(result).isFalse();
            verify(repository).existsById(9999999);
        }

        @Test
        @DisplayName("a repository failure → TechnicalFailureException instead of a raw DataAccessException")
        void existsByCodeDataAccessException_throwsTechnicalFailure() {
            when(repository.existsById(1234567))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            assertThatThrownBy(() -> gateway.existsByCode(Code.create(1234567)))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity")
                    .hasMessageContaining("db down");
        }
    }

    @Nested
    @DisplayName("save (UPSERT + reload)")
    class Save {

        @Test
        @DisplayName("happy path → Result.Ok(provider), save + reload invoked, forpagCode applied verbatim")
        void saveHappyPath_persistsAndReturnsReloadedProvider() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(input, "00", ES_PROJECTION);
            when(repository.save(any(ProviderEntity.class))).thenReturn(entity);
            when(repository.findById(1234567)).thenReturn(Optional.of(entity));

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            Provider out = ((Result.Ok<Provider, TechnicalError>) result).value();
            assertThat(out.identification().code().value()).isEqualTo(1234567);
            verify(repository, times(1)).save(any(ProviderEntity.class));
            verify(repository, times(1)).findById(1234567);
        }

        @Test
        @DisplayName("null billingAddress → save still runs (postal projection null tolerated)")
        void saveNullBillingAddress_skipsPostalLookup() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(7654321)
                    .withoutBillingAddress()
                    .build();
            ProviderEntity entity = ProviderEntityMapper.toEntity(input, "00", null);
            when(repository.save(any(ProviderEntity.class))).thenReturn(entity);
            when(repository.findById(7654321)).thenReturn(Optional.of(entity));

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, null);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(repository, times(1)).save(any(ProviderEntity.class));
        }
    }

    @Nested
    @DisplayName("save framework errors (5xx) → Result.Error(TechnicalError)")
    class SaveTechnical {

        @Test
        @DisplayName("reload finds no row → Result.Error(PersistenceFailure) instead of an IllegalStateException")
        void saveWithoutReloadedRow_returnsTechnicalError() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Error.class);
            TechnicalError cause =
                    ((Result.Error<Provider, TechnicalError>) result).cause();
            assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
            assertThat(((TechnicalError.PersistenceFailure) cause).message())
                    .contains("persistence_failure")
                    .contains("missing after save");
        }

        @Test
        @DisplayName("DataAccessException on save → Result.Error(PersistenceFailure) without propagation")
        void saveDataAccessException_returnsTechnicalError() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();
            when(repository.save(any(ProviderEntity.class)))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Error.class);
            TechnicalError cause =
                    ((Result.Error<Provider, TechnicalError>) result).cause();
            assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
            assertThat(((TechnicalError.PersistenceFailure) cause).message())
                    .contains("connectivity")
                    .contains("db down");
        }
    }
}
