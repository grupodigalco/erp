package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DocumentDates value object")
class DocumentDatesTest {

    @Test
    @DisplayName("the order date is mandatory and the other two dates are optional")
    void theOrderDateIsMandatoryAndTheOtherTwoDatesAreOptional() {
        DocumentDates dates = DocumentDates.create(null, null, Date.of(LocalDate.of(2026, 3, 1)));

        assertThat(dates.orderDate().value()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(dates.issueDate()).isNull();
        assertThat(dates.deliveryDate()).isNull();
    }

    @Test
    @DisplayName("an absent order date is rejected")
    void anAbsentOrderDateIsRejected() {
        assertThatThrownBy(() -> DocumentDates.create(null, null, null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("dates.orderDate");
    }
}
