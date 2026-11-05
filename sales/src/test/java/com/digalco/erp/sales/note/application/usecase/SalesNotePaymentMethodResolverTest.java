package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.result.Result;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNotePaymentMethodResolver (RF-7d sales note consistency audit)")
class SalesNotePaymentMethodResolverTest {

    private static final String PAYMENT_METHOD_NAME = "Transfer";

    private static final String PAYMENT_METHOD_CODE = "30";

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final SalesNotePaymentMethodResolver resolver =
            new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase);

    @Test
    @DisplayName("resolves an absent projection without consulting the catalogue when the note carries no payment method")
    void resolve_without_a_payment_method_returns_an_absent_projection_without_consulting_the_catalogue() {
        PaymentMethodProjection projection = resolver.resolve(null);

        assertThat(projection).isNull();
        verify(locatePaymentMethodUseCase, never()).locate(any());
    }

    @Test
    @DisplayName("resolves the catalogue projection of a known payment method")
    void resolve_with_a_known_payment_method_returns_the_catalogue_projection() {
        PaymentMethodProjection expected = new PaymentMethodProjection(PAYMENT_METHOD_CODE, PAYMENT_METHOD_NAME, false);
        when(locatePaymentMethodUseCase.locate(PAYMENT_METHOD_NAME)).thenReturn(new Result.Ok<>(expected));

        PaymentMethodProjection projection = resolver.resolve(aPaymentMethod());

        assertThat(projection).isEqualTo(expected);
    }

    @Test
    @DisplayName("raises SalesNotePaymentMethodNotFoundException when the payment method does not exist")
    void resolve_with_an_unknown_payment_method_raises_the_not_found_exception() {
        when(locatePaymentMethodUseCase.locate(PAYMENT_METHOD_NAME))
                .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound(PAYMENT_METHOD_NAME)));

        assertThatThrownBy(() -> resolver.resolve(aPaymentMethod()))
                .isInstanceOf(SalesNotePaymentMethodNotFoundException.class)
                .hasMessageContaining(PAYMENT_METHOD_NAME);
    }

    @Test
    @DisplayName("raises InvalidSalesNoteValueException when the payment method is invalid")
    void resolve_with_an_invalid_payment_method_raises_the_invalid_value_exception() {
        when(locatePaymentMethodUseCase.locate(PAYMENT_METHOD_NAME))
                .thenReturn(new Result.Error<>(new PaymentMethodError.Validation("unknown value")));

        assertThatThrownBy(() -> resolver.resolve(aPaymentMethod()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining(PAYMENT_METHOD_NAME);
    }

    @Test
    @DisplayName("raises SalesNotePaymentMethodLookupException when the catalogue fails technically")
    void resolve_with_a_technical_catalogue_failure_raises_the_lookup_exception() {
        when(locatePaymentMethodUseCase.locate(PAYMENT_METHOD_NAME))
                .thenReturn(new Result.Error<>(new PaymentMethodError.Technical("the catalogue is unreachable")));

        assertThatThrownBy(() -> resolver.resolve(aPaymentMethod()))
                .isInstanceOf(SalesNotePaymentMethodLookupException.class)
                .hasMessageContaining("the catalogue is unreachable");
    }

    private static PaymentMethod aPaymentMethod() {
        return PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), PaymentDays.of(List.of(10, 20)),
                null, null);
    }
}
