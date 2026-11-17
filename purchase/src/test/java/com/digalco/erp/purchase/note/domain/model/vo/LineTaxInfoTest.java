package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineTaxInfo value object")
class LineTaxInfoTest {

    @Test
    @DisplayName("the tax info of a line carries its category and its rate")
    void theTaxInfoOfALineCarriesItsCategoryAndItsRate() {
        LineTaxInfo taxInfo = LineTaxInfo.create(ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00")));

        assertThat(taxInfo.vatType()).isEqualTo(ProductVatType.REDUCED);
        assertThat(taxInfo.vatRate().value()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("an absent VAT category is rejected")
    void anAbsentVatCategoryIsRejected() {
        assertThatThrownBy(() -> LineTaxInfo.create(null, VatRate.create(new BigDecimal("10.00"))))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("taxInfo.vatType");
    }

    @Test
    @DisplayName("an absent VAT rate is rejected")
    void anAbsentVatRateIsRejected() {
        assertThatThrownBy(() -> LineTaxInfo.create(ProductVatType.STANDARD, null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("taxInfo.vatRate");
    }
}
