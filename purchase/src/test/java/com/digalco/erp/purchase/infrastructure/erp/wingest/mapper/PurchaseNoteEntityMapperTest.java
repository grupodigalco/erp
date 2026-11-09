package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.application.error.PaymentMethodCodeTooLongException;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
