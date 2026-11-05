package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNoteAlreadyInvoicedExceptionTest {

    @Test
    @DisplayName("The exception exposes the identity of the already invoiced sales note")
    void the_exception_exposes_the_identity_of_the_already_invoiced_sales_note() {
        SalesNoteAlreadyInvoicedException exception =
                new SalesNoteAlreadyInvoicedException(Exercise.create(2026), NoteNumber.create(42));

        assertThat(exception.getMessage())
                .isEqualTo("Sales note '2026/42' is already invoiced in the external ERP");
        assertThat(exception.exercise()).isEqualTo(Exercise.create(2026));
        assertThat(exception.number()).isEqualTo(NoteNumber.create(42));
        assertThat(exception).isInstanceOf(DomainException.class);
    }
}
