package com.digalco.erp.shared.application.usecase;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocatePaymentMethodUseCaseImpl single-step orchestrator")
class LocatePaymentMethodUseCaseImplTest {

    private static final String NAME_30_DAY = "30-day Receipt";
    private static final String NAME_BANK_TRANSFER = "Bank transfer";
    private static final String NAME_OBSOLETE = "Obsolete Payment Method";

    private static final String CODE_30_DAY = "00";
    private static final String CODE_UNKNOWN = "99";

    private static final PaymentMethodProjection PROJECTION_30_DAY =
            new PaymentMethodProjection("00", "30-day Receipt", true);

    @Mock
    private ErpPaymentMethodGateway gateway;

    @InjectMocks
    private LocatePaymentMethodUseCaseImpl useCase;

    @Test
    @DisplayName("scenario 1: hit returns Ok carrying the projection; port invoked exactly once")
    void hit_returnsOkWithSinglePortInvocation() {
        when(gateway.findByName(NAME_30_DAY))
                .thenReturn(Optional.of(PROJECTION_30_DAY));

        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locate(NAME_30_DAY);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PaymentMethodProjection, PaymentMethodError>) result).value())
                .isEqualTo(PROJECTION_30_DAY);

        verify(gateway, times(1)).findByName(NAME_30_DAY);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 2: miss returns Error(NotFound) carrying the verbatim requested name")
    void miss_returnsNotFound_carryingTheName() {
        when(gateway.findByName(NAME_OBSOLETE))
                .thenReturn(Optional.empty());

        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locate(NAME_OBSOLETE);

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.NotFound.class);
        assertThat(((PaymentMethodError.NotFound) cause).name()).isEqualTo(NAME_OBSOLETE);

        verify(gateway, times(1)).findByName(NAME_OBSOLETE);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 3: null name short-circuits to Validation; port NEVER invoked")
    void nullName_shortCircuits_withoutPortCall() {
        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locate(null);

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.Validation.class);
        assertThat(((PaymentMethodError.Validation) cause).message())
                .isEqualTo("paymentMethod name is required");

        verify(gateway, never()).findByName(null);
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 4: blank (whitespace-only) name short-circuits to Validation; port NEVER invoked")
    void blankName_shortCircuits_withoutPortCall() {
        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locate("   ");

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.Validation.class);
        assertThat(((PaymentMethodError.Validation) cause).message())
                .isEqualTo("paymentMethod name is required");

        verify(gateway, never()).findByName("   ");
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 5: empty name short-circuits to Validation; port NEVER invoked")
    void emptyName_shortCircuits_withoutPortCall() {
        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locate("");

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.Validation.class);
        assertThat(((PaymentMethodError.Validation) cause).message())
                .isEqualTo("paymentMethod name is required");

        verify(gateway, never()).findByName("");
        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("locateByCode hit returns Ok carrying the projection of that code")
    void locateByCode_hit_returnsOkWithTheProjection() {
        when(gateway.findByCode(CODE_30_DAY))
                .thenReturn(Optional.of(PROJECTION_30_DAY));

        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locateByCode(CODE_30_DAY);

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(((Result.Ok<PaymentMethodProjection, PaymentMethodError>) result).value())
                .isEqualTo(PROJECTION_30_DAY);

        verify(gateway, times(1)).findByCode(CODE_30_DAY);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("locateByCode miss returns Error(NotFound) carrying the requested code")
    void locateByCode_miss_returnsNotFound_carryingTheCode() {
        when(gateway.findByCode(CODE_UNKNOWN))
                .thenReturn(Optional.empty());

        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locateByCode(CODE_UNKNOWN);

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.NotFound.class);
        assertThat(((PaymentMethodError.NotFound) cause).name()).isEqualTo(CODE_UNKNOWN);

        verify(gateway, times(1)).findByCode(CODE_UNKNOWN);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("locateByCode with a null code short-circuits to Validation; port NEVER invoked")
    void locateByCode_nullCode_shortCircuits_withoutPortCall() {
        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locateByCode(null);

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.Validation.class);
        assertThat(((PaymentMethodError.Validation) cause).message())
                .isEqualTo("paymentMethod code is required");

        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("locateByCode with a blank code short-circuits to Validation; port NEVER invoked")
    void locateByCode_blankCode_shortCircuits_withoutPortCall() {
        Result<PaymentMethodProjection, PaymentMethodError> result = useCase.locateByCode("   ");

        assertThat(result).isInstanceOf(Result.Error.class);
        PaymentMethodError cause =
                ((Result.Error<PaymentMethodProjection, PaymentMethodError>) result).cause();
        assertThat(cause).isInstanceOf(PaymentMethodError.Validation.class);
        assertThat(((PaymentMethodError.Validation) cause).message())
                .isEqualTo("paymentMethod code is required");

        verifyNoInteractions(gateway);
    }

    @Test
    @DisplayName("locateByCode propagates the framework exception of the port unchecked")
    void locateByCode_propagatesRuntimeExceptionFromPort() {
        when(gateway.findByCode(CODE_30_DAY))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        assertThatThrownBy(() -> useCase.locateByCode(CODE_30_DAY))
                .isInstanceOf(DataAccessResourceFailureException.class);

        verify(gateway, times(1)).findByCode(CODE_30_DAY);
        verifyNoMoreInteractions(gateway);
    }

    @Test
    @DisplayName("scenario 6: framework exception from port propagates unchecked (NO Result translation)")
    void propagatesRuntimeExceptionFromPort() {
        // The port returns Optional, not Result; framework failures propagate as
        // unchecked exceptions. The use case is Spring-free and does not translate.
        when(gateway.findByName(NAME_BANK_TRANSFER))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        assertThatThrownBy(() -> useCase.locate(NAME_BANK_TRANSFER))
                .isInstanceOf(DataAccessResourceFailureException.class);

        verify(gateway, times(1)).findByName(NAME_BANK_TRANSFER);
        verifyNoMoreInteractions(gateway);
    }
}