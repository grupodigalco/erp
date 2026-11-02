package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.exception.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNotePaymentMethodLookupExceptionTest {

    @Test
    @DisplayName("The exception carries the technical message and is not a domain error")
    void the_exception_carries_the_technical_message_and_is_not_a_domain_error() {
        SalesNotePaymentMethodLookupException exception =
                new SalesNotePaymentMethodLookupException("the catalogue is unreachable");

        assertThat(exception.getMessage()).isEqualTo("the catalogue is unreachable");
        assertThat(exception.technicalMessage()).isEqualTo("the catalogue is unreachable");
        assertThat(exception).isNotInstanceOf(DomainException.class);
    }
}
