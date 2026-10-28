package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentDatesTest {

    @Test
    @DisplayName("create with the three dates exposes them through the accessors")
    void create_with_the_three_dates_exposes_them_through_the_accessors() {
        Date issueDate = Date.of(LocalDate.of(2024, 1, 10));
        Date deliveryDate = Date.of(LocalDate.of(2024, 1, 12));
        Date orderDate = Date.of(LocalDate.of(2024, 1, 15));

        DocumentDates dates = DocumentDates.create(issueDate, deliveryDate, orderDate);

        assertThat(dates.issueDate()).isEqualTo(issueDate);
        assertThat(dates.deliveryDate()).isEqualTo(deliveryDate);
        assertThat(dates.orderDate()).isEqualTo(orderDate);
    }

    @Test
    @DisplayName("create with only the order date leaves the issue and delivery dates null")
    void create_with_only_the_order_date_leaves_the_optional_dates_null() {
        Date orderDate = Date.of(LocalDate.of(2024, 1, 15));

        DocumentDates dates = DocumentDates.create(null, null, orderDate);

        assertThat(dates.issueDate()).isNull();
        assertThat(dates.deliveryDate()).isNull();
        assertThat(dates.orderDate()).isEqualTo(orderDate);
    }

    @Test
    @DisplayName("create with a null order date is rejected")
    void create_with_a_null_order_date_is_rejected() {
        assertThatThrownBy(() -> DocumentDates.create(null, null, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("orderDate");
    }

    @Test
    @DisplayName("the bypass constructor accepts a null order date")
    void the_bypass_constructor_accepts_a_null_order_date() {
        DocumentDates dates = new DocumentDates(null, null, null);

        assertThat(dates.issueDate()).isNull();
        assertThat(dates.deliveryDate()).isNull();
        assertThat(dates.orderDate()).isNull();
    }
}
