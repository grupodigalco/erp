package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.exception.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNoteAlreadyInvoicedExceptionTest {

    @Test
    @DisplayName("The exception exposes the identity of the already invoiced sales note")
    void the_exception_exposes_the_identity_of_the_already_invoiced_sales_note() {
        SalesNoteAlreadyInvoicedException exception = new SalesNoteAlreadyInvoicedException(2026, 1, 42);

        assertThat(exception.getMessage())
                .isEqualTo("Sales note '2026/1/42' is already invoiced in the external ERP");
        assertThat(exception.exercise()).isEqualTo(2026);
        assertThat(exception.series()).isEqualTo(1);
        assertThat(exception.number()).isEqualTo(42);
        assertThat(exception).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("The exception without a series exposes only the exercise and the number")
    void the_exception_without_a_series_exposes_the_exercise_and_the_number() {
        SalesNoteAlreadyInvoicedException exception =
                SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(2026, 42);

        assertThat(exception.getMessage())
                .isEqualTo("Sales note '2026/42' is already invoiced in the external ERP");
        assertThat(exception.exercise()).isEqualTo(2026);
        assertThat(exception.number()).isEqualTo(42);
        assertThat(exception).isInstanceOf(DomainException.class);
    }
}
