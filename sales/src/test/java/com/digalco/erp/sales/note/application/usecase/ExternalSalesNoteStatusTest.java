package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExternalSalesNoteStatusTest {

    @Test
    @DisplayName("A not found status does not exist, is not invoiced and has no total")
    void a_not_found_status_does_not_exist_is_not_invoiced_and_has_no_total() {
        ExternalSalesNoteStatus status = ExternalSalesNoteStatus.notFound();

        assertThat(status.exists()).isFalse();
        assertThat(status.invoiced()).isFalse();
        assertThat(status.total()).isNull();
    }

    @Test
    @DisplayName("An invoiced status keeps the invoiced flag and the total")
    void an_invoiced_status_keeps_the_invoiced_flag_and_the_total() {
        ExternalSalesNoteStatus status = new ExternalSalesNoteStatus(true, true, new BigDecimal("1210.00"));

        assertThat(status.exists()).isTrue();
        assertThat(status.invoiced()).isTrue();
        assertThat(status.total()).isEqualByComparingTo("1210.00");
    }
}
