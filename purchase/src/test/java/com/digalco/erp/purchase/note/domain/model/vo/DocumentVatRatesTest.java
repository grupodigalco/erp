package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DocumentVatRates value object")
class DocumentVatRatesTest {

    @Test
    @DisplayName("the rate of a VAT category is found")
    void theRateOfAVatCategoryIsFound() {
        DocumentVatRates rates = DocumentVatRates.create(
                Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))));

        assertThat(rates.findRate(ProductVatType.STANDARD)).isPresent();
        assertThat(rates.findRate(ProductVatType.REDUCED)).isEmpty();
        assertThat(rates.findRate(null)).isEmpty();
    }

    @Test
    @DisplayName("an absent map of rates is rejected")
    void anAbsentMapOfRatesIsRejected() {
        assertThatThrownBy(() -> DocumentVatRates.create(null))
                .isInstanceOf(InvalidPurchaseNoteException.class);
    }

    @Test
    @DisplayName("a null rate is rejected")
    void aNullRateIsRejected() {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        rates.put(ProductVatType.STANDARD, null);

        assertThatThrownBy(() -> DocumentVatRates.create(rates))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("rate must not be null");
    }
}
