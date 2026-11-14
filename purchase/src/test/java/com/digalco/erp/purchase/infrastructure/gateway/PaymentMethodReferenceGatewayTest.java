package com.digalco.erp.purchase.infrastructure.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.application.usecase.PurchaseNotePaymentMethodLookupException;
import com.digalco.erp.purchase.application.usecase.PurchaseNotePaymentMethodNotFoundException;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PaymentMethodReferenceGateway — the vendor neutral adapter of the payment method reference port")
class PaymentMethodReferenceGatewayTest {

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final PaymentMethodReferenceGateway gateway =
            new PaymentMethodReferenceGateway(locatePaymentMethodUseCase);

    @Test
    @DisplayName("An existing payment method answers its catalogue projection")
    void resolve_answers_the_projection_of_an_existing_payment_method() {
        when(locatePaymentMethodUseCase.locate("Contado"))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("01", "Contado", false)));

        assertThat(gateway.resolve(PaymentMethod.create(PaymentMethodName.create("Contado"), null, null, null)))
                .isEqualTo(new PaymentMethodProjection("01", "Contado", false));
    }

    @Test
    @DisplayName("A missing payment method is rejected as a missing reference")
    void resolve_rejects_a_missing_payment_method_as_a_missing_reference() {
        when(locatePaymentMethodUseCase.locate("Contado"))
                .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound("Contado")));

        assertThatThrownBy(() -> gateway.resolve(
                PaymentMethod.create(PaymentMethodName.create("Contado"), null, null, null)))
                .isInstanceOf(PurchaseNotePaymentMethodNotFoundException.class)
                .extracting(failure -> ((PurchaseNotePaymentMethodNotFoundException) failure).errorCode())
                .isEqualTo("payment_method_not_found");
    }

    @Test
    @DisplayName("An invalid payment method is rejected as a malformed payload")
    void resolve_rejects_an_invalid_payment_method_as_a_malformed_payload() {
        when(locatePaymentMethodUseCase.locate("Contado"))
                .thenReturn(new Result.Error<>(new PaymentMethodError.Validation("the catalogue is corrupted")));

        assertThatThrownBy(() -> gateway.resolve(
                PaymentMethod.create(PaymentMethodName.create("Contado"), null, null, null)))
                .isInstanceOf(InvalidPurchaseNoteValueException.class);
    }

    @Test
    @DisplayName("A technical failure of the catalogue is rejected as a technical failure")
    void resolve_rejects_a_technical_failure_of_the_catalogue_as_a_technical_failure() {
        when(locatePaymentMethodUseCase.locate("Contado"))
                .thenReturn(new Result.Error<>(new PaymentMethodError.Technical("db down")));

        assertThatThrownBy(() -> gateway.resolve(
                PaymentMethod.create(PaymentMethodName.create("Contado"), null, null, null)))
                .isInstanceOf(PurchaseNotePaymentMethodLookupException.class);
    }

    @Test
    @DisplayName("An absent payment method answers an absent projection without asking the catalogue")
    void resolve_answers_an_absent_projection_for_an_absent_payment_method() {
        assertThat(gateway.resolve(null)).isNull();
    }
}
