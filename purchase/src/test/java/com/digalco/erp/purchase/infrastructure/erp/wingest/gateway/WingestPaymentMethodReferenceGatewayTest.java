package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("WingestPaymentMethodReferenceGateway — the Wingest adapter of the payment method reference port")
class WingestPaymentMethodReferenceGatewayTest {

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final WingestPaymentMethodReferenceGateway gateway =
            new WingestPaymentMethodReferenceGateway(locatePaymentMethodUseCase);

    @Test
    @DisplayName("An existing payment method answers true")
    void existsPaymentMethod_answers_true_for_an_existing_payment_method() {
        PaymentMethodCode paymentMethodCode = PaymentMethodCode.create("01");
        when(locatePaymentMethodUseCase.locateByCode("01"))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("01", "Cash", false)));

        assertThat(gateway.existsPaymentMethod(paymentMethodCode)).isTrue();
    }

    @Test
    @DisplayName("A missing payment method answers false")
    void existsPaymentMethod_answers_false_for_a_missing_payment_method() {
        PaymentMethodCode paymentMethodCode = PaymentMethodCode.create("01");
        when(locatePaymentMethodUseCase.locateByCode("01"))
                .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound("01")));

        assertThat(gateway.existsPaymentMethod(paymentMethodCode)).isFalse();
    }
}
