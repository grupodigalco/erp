package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.exception.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNotePaymentMethodNotFoundExceptionTest {

    @Test
    @DisplayName("The exception exposes the name of the payment method that does not exist")
    void the_exception_exposes_the_name_of_the_unknown_payment_method() {
        SalesNotePaymentMethodNotFoundException exception =
                new SalesNotePaymentMethodNotFoundException("Transfer");

        assertThat(exception.getMessage())
                .isEqualTo("Payment method 'Transfer' does not exist in the external ERP");
        assertThat(exception.paymentMethodName()).isEqualTo("Transfer");
        assertThat(exception).isInstanceOf(DomainException.class);
    }
}
