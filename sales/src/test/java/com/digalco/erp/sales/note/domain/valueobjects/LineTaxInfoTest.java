package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineTaxInfo value object")
class LineTaxInfoTest {

    @Test
    @DisplayName("create keeps the vat type and the vat rate")
    void create_keeps_the_vat_type_and_the_vat_rate() {
        VatRate rate = VatRate.create(new BigDecimal("21.00"));

        LineTaxInfo taxInfo = LineTaxInfo.create(ProductVatType.STANDARD, rate);

        assertThat(taxInfo.vatType()).isEqualTo(ProductVatType.STANDARD);
        assertThat(taxInfo.vatRate()).isEqualTo(rate);
    }

    @Test
    @DisplayName("create with a null vat type is rejected")
    void create_with_a_null_vat_type_is_rejected() {
        assertThatThrownBy(() -> LineTaxInfo.create(null, VatRate.create(new BigDecimal("21.00"))))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("vatType");
    }

    @Test
    @DisplayName("create with a null vat rate is rejected")
    void create_with_a_null_vat_rate_is_rejected() {
        assertThatThrownBy(() -> LineTaxInfo.create(ProductVatType.STANDARD, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("vatRate");
    }
}
