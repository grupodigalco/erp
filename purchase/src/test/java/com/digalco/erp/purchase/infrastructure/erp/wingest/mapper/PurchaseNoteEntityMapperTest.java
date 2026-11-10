package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.application.error.PaymentMethodCodeTooLongException;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;

import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PurchaseNoteEntityMapper — the capacity guard of the FORPAG column")
class PurchaseNoteEntityMapperTest {

    @Test
    @DisplayName("A payment method code within the ERP capacity is accepted")
    void requireForpagCapacity_accepts_a_code_within_the_capacity() {
        assertThatCode(() -> PurchaseNoteEntityMapper.requireForpagCapacity(PaymentMethodCode.create("C1")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("A payment method code longer than the ERP capacity is rejected without echoing the value")
    void requireForpagCapacity_rejects_a_code_longer_than_the_capacity() {
        assertThatThrownBy(() -> PurchaseNoteEntityMapper.requireForpagCapacity(PaymentMethodCode.create("ABC")))
                .isInstanceOf(PaymentMethodCodeTooLongException.class)
                .hasMessageContaining("2")
                .hasMessageContaining("3")
                .hasMessageNotContaining("ABC");
    }

    @Test
    @DisplayName("The capacity of the FORPAG column is the capacity of the entity column")
    void the_forpag_capacity_mirrors_the_entity_column() {
        assertThat(PurchaseNoteEntityMapper.FORPAG_MAX).isEqualTo(2);
    }

    @Test
    @DisplayName("The issue date is written at the start of its day")
    void toEntity_writes_the_issue_date_at_the_start_of_the_day() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(LocalDate.of(2026, 3, 1)), 0L);

        assertThat(entity.getDates().getFecalb()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
        assertThat(entity.getDates().getFecped()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("A missing issue date does not fail and does not write a missing value in the date columns")
    void toEntity_skips_a_missing_issue_date() {
        assertThatCode(() -> PurchaseNoteEntityMapper.toEntity(aNote(null), 0L)).doesNotThrowAnyException();

        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(null), 0L);
        assertThat(entity.getDates().getFecalb()).isNotNull();
        assertThat(entity.getDates().getFecped()).isNotNull();
    }

    @Test
    @DisplayName("The update of a note without issue date does not fail")
    void updateEntity_skips_a_missing_issue_date() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(LocalDate.of(2026, 3, 1)), 0L);

        assertThatCode(() -> PurchaseNoteEntityMapper.updateEntity(entity, aNote(null)))
                .doesNotThrowAnyException();
    }

    private static PurchaseNote aNote(LocalDate issueDate) {
        return new PurchaseNote(
                PurchaseNoteId.create(26, 100),
                issueDate,
                Code.create(42),
                PaymentMethodCode.create("C1"),
                MonetaryAmount.create(new BigDecimal("30.00")),
                MonetaryAmount.create(new BigDecimal("6.30")),
                MonetaryAmount.create(new BigDecimal("36.30")),
                List.of(PurchaseNoteLine.create(1, "ART-1", Quantity.create(new BigDecimal("2.000000")),
                        MonetaryAmount.create(new BigDecimal("15.00")),
                        MonetaryAmount.create(new BigDecimal("30.00")), "raw material")));
    }
}
