package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.SyncError;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestProviderGateway (UPSERT + reload + truncation guards)")
class WingestProviderGatewayTest {

    private static final PostalCodeProjection ES_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PaymentMethodProjection ES_PAYMENT =
            new PaymentMethodProjection("00", "Recibo 30 días", true);

    private WingestProviderJpaRepository repository;
    private LocatePostalCodeUseCase postalUseCase;
    private LocatePaymentMethodUseCase paymentUseCase;
    private ErpProviderGateway gateway;

    @BeforeEach
    void setUp() {
        repository = mock(WingestProviderJpaRepository.class);
        postalUseCase = mock(LocatePostalCodeUseCase.class);
        paymentUseCase = mock(LocatePaymentMethodUseCase.class);
        gateway = new WingestProviderGateway(postalUseCase, paymentUseCase, repository);

        when(postalUseCase.locate(any(), anyString())).thenReturn(new Result.Ok<>(ES_PROJECTION));
        when(paymentUseCase.locate(anyString())).thenReturn(new Result.Ok<>(ES_PAYMENT));
        when(repository.findById(anyInt())).thenReturn(Optional.empty());
    }

    @Nested
    @DisplayName("findByCode (read-only)")
    class FindByCode {

        @Test
        @DisplayName("row missing → Optional.empty() and lookups NOT called")
        void findByCodeRowMissing_returnsEmpty() {
            Optional<Provider> result = gateway.findByCode(Code.create(1234567));

            assertThat(result).isEmpty();
            verify(repository).findById(1234567);
            verify(postalUseCase, never()).locate(any(), anyString());
        }

        @Test
        @DisplayName("row present → Optional.of(provider) and resolves postal projection")
        void findByCodeRowPresent_returnsProviderWithPostalProjection() {
            Provider seed = ProviderMother.aValidProvider().withCode(1234567).build();
            ProviderEntity seeded = ProviderEntityMapper.toEntity(
                    seed, ES_PROJECTION, ES_PAYMENT, seed.commercial().currency());
            when(repository.findById(1234567)).thenReturn(Optional.of(seeded));

            Optional<Provider> result = gateway.findByCode(Code.create(1234567));

            assertThat(result).isPresent();
            assertThat(result.get().identification().code().value()).isEqualTo(1234567);
        }

        @Test
        @DisplayName("null billingAddress → entity persists without crash and findByCode rehydrates")
        void findByCode_nullBillingAddress_isToleratedAndRehydrates() {
            Provider seed = ProviderMother.aValidProvider()
                    .withCode(7654321)
                    .withoutBillingAddress()
                    .build();
            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    seed, null, ES_PAYMENT, seed.commercial().currency());
            when(repository.findById(7654321)).thenReturn(Optional.of(entity));

            Optional<Provider> result = gateway.findByCode(Code.create(7654321));

            assertThat(result).isPresent();
        }
    }

    @Nested
    @DisplayName("sync (UPSERT + reload)")
    class Sync {

        @Test
        @DisplayName("happy path → Result.Ok(provider), save + reload invoked, projections resolved")
        void syncHappyPath_persistsAndReturnsReloadedProvider() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    input, ES_PROJECTION, ES_PAYMENT, input.commercial().currency());
            when(repository.save(any(ProviderEntity.class))).thenReturn(entity);
            when(repository.findById(1234567)).thenReturn(Optional.of(entity));

            Result<Provider, SyncError> result = gateway.sync(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            Provider out = ((Result.Ok<Provider, SyncError>) result).value();
            assertThat(out.identification().code().value()).isEqualTo(1234567);
            verify(repository, times(1)).save(any(ProviderEntity.class));
            verify(repository, times(1)).findById(1234567);
            verify(postalUseCase).locate(any(), eq("15010"));
            verify(paymentUseCase).locate(eq("Recibo 30 días"));
        }

        @Test
        @DisplayName("null billingAddress → postalUseCase NOT called; save still runs")
        void syncNullBillingAddress_skipsPostalLookup() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(7654321)
                    .withoutBillingAddress()
                    .build();
            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    input, null, ES_PAYMENT, input.commercial().currency());
            when(repository.save(any(ProviderEntity.class))).thenReturn(entity);
            when(repository.findById(7654321)).thenReturn(Optional.of(entity));

            Result<Provider, SyncError> result = gateway.sync(input);

            assertThat(result).isInstanceOf(Result.Ok.class);
            verify(postalUseCase, never()).locate(any(), anyString());
            verify(repository, times(1)).save(any(ProviderEntity.class));
        }
    }

    @Nested
    @DisplayName("sync truncation guards (order: CIF → paymentDays → lookups → save)")
    class SyncTruncation {

        @Test
        @DisplayName("cif > 20 chars → Result.Error(ValidationError), save NOT invoked")
        void cifOverCap_returnsErrorAndNoSave() {
            Provider bad = ProviderMother.aValidProvider()
                    .withCode(1234567)
                    .withVatNumber("X".repeat(21))
                    .build();

            Result<Provider, SyncError> result = gateway.sync(bad);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<Provider, SyncError>) result).cause())
                    .isInstanceOf(SyncError.ValidationError.class);
            verify(repository, never()).save(any());
            verify(postalUseCase, never()).locate(any(), anyString());
            verify(paymentUseCase, never()).locate(anyString());
        }

        @Test
        @DisplayName("paymentDays > 2 → Result.Error(ValidationError), save NOT invoked")
        void paymentDaysOverCap_returnsErrorAndNoSave() {
            Provider bad = ProviderMother.aValidProvider()
                    .withCode(1234567)
                    .withPaymentDays(List.of(5, 15, 30))
                    .build();

            Result<Provider, SyncError> result = gateway.sync(bad);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<Provider, SyncError>) result).cause())
                    .isInstanceOf(SyncError.ValidationError.class);
            verify(repository, never()).save(any());
            verify(postalUseCase, never()).locate(any(), anyString());
            verify(paymentUseCase, never()).locate(anyString());
        }

        @Test
        @DisplayName("postal NotFound → Result.Error(ValidationError), save NOT invoked")
        void postalNotFound_returnsErrorAndNoSave() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();
            when(postalUseCase.locate(any(), anyString()))
                    .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));

            Result<Provider, SyncError> result = gateway.sync(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            SyncError cause =
                    ((Result.Error<Provider, SyncError>) result).cause();
            assertThat(cause).isInstanceOf(SyncError.ValidationError.class);
            assertThat(((SyncError.ValidationError) cause).message())
                    .contains("postal");
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("paymentMethod NotFound → Result.Error(ValidationError), save NOT invoked")
        void paymentMethodNotFound_returnsErrorAndNoSave() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();
            when(paymentUseCase.locate(anyString()))
                    .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound("Recibo 30 días")));

            Result<Provider, SyncError> result = gateway.sync(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            assertThat(((Result.Error<Provider, SyncError>) result).cause())
                    .isInstanceOf(SyncError.ValidationError.class);
            verify(repository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("sync framework errors (5xx) → Result.Error(TechnicalError)")
    class SyncTechnical {

        @Test
        @DisplayName("DataAccessException on save → Result.Error(TechnicalError) without propagation")
        void saveDataAccessException_returnsTechnicalError() {
            Provider input = ProviderMother.aValidProvider().withCode(1234567).build();
            when(repository.save(any(ProviderEntity.class)))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            Result<Provider, SyncError> result = gateway.sync(input);

            assertThat(result).isInstanceOf(Result.Error.class);
            SyncError cause =
                    ((Result.Error<Provider, SyncError>) result).cause();
            assertThat(cause).isInstanceOf(SyncError.TechnicalError.class);
            assertThat(((SyncError.TechnicalError) cause).message())
                    .contains("db down");
        }
    }
}
