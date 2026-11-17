package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("WingestCustomerGateway (persistence only — UPSERT + reload)")
class WingestCustomerGatewayTest {

    private static final PostalCodeProjection ES_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PaymentMethodProjection PM_PROJECTION =
            new PaymentMethodProjection("00", "Recibo 30 días", false);

    private WingestCustomerJpaRepository repository;
    private WingestCustomerGateway gateway;

    @BeforeEach
    void setUp() {
        repository = mock(WingestCustomerJpaRepository.class);
        gateway = new WingestCustomerGateway(repository);
    }

    @Test
    @DisplayName("a data access failure on save becomes a technical error instead of propagating")
    void saveDataAccessException_returnsTechnicalError() {
        Customer input = CustomerMother.aValidCustomer().withCode(1234567).build();
        when(repository.save(any()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        Result<Customer, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

        assertThat(result).isInstanceOf(Result.Error.class);
        TechnicalError cause = ((Result.Error<Customer, TechnicalError>) result).cause();
        assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
        assertThat(((TechnicalError.PersistenceFailure) cause).message())
                .contains("connectivity")
                .contains("db down");
    }

    @Test
    @DisplayName("a reload that finds no row becomes a technical error instead of an IllegalStateException")
    void saveWithoutReloadedRow_returnsTechnicalError() {
        Customer input = CustomerMother.aValidCustomer().withCode(1234567).build();
        when(repository.findById(1234567)).thenReturn(Optional.empty());

        Result<Customer, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

        assertThat(result).isInstanceOf(Result.Error.class);
        TechnicalError cause = ((Result.Error<Customer, TechnicalError>) result).cause();
        assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
        assertThat(((TechnicalError.PersistenceFailure) cause).message())
                .contains("persistence_failure")
                .contains("missing after save");
    }

    @Test
    @DisplayName("a data access failure on the reference read becomes a technical failure instead of propagating")
    void findReferenceByCodeDataAccessException_throwsTechnicalFailure() {
        when(repository.findById(1234567))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.findReferenceByCode(Code.create(1234567)))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }
}
