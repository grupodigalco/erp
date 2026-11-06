package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TaxConfigurationTest {

    private static DocumentVatRates ratesWith(ProductVatType vatType, String rate) {
        Map<ProductVatType, VatRate> source = new LinkedHashMap<>();
        source.put(vatType, VatRate.create(new BigDecimal(rate)));
        return DocumentVatRates.create(source);
    }

    @Test
    @DisplayName("create with a null vat regime is rejected")
    void create_with_null_vat_regime_is_rejected() {
        assertThatThrownBy(() -> TaxConfiguration.create(null, VatExemption.NONE,
                DocumentVatRates.create(new LinkedHashMap<>()), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("vatRegime");
    }

    @Test
    @DisplayName("create with a null vat exemption is rejected")
    void create_with_null_vat_exemption_is_rejected() {
        assertThatThrownBy(() -> TaxConfiguration.create(VatRegime.of("ES"), null,
                DocumentVatRates.create(new LinkedHashMap<>()), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("vatExemption");
    }

    @Test
    @DisplayName("create with null document vat rates is rejected")
    void create_with_null_document_vat_rates_is_rejected() {
        assertThatThrownBy(() -> TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE, null, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("documentVatRates");
    }

    @Test
    @DisplayName("rateFor returns the rate mapped to the category")
    void rateFor_returns_mapped_rate() {
        TaxConfiguration configuration = TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                ratesWith(ProductVatType.STANDARD, "21.00"), null);

        assertThat(configuration.rateFor(ProductVatType.STANDARD).value()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("rateFor for an absent category returns the zero rate")
    void rateFor_for_absent_category_returns_zero_rate() {
        TaxConfiguration configuration = TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                ratesWith(ProductVatType.STANDARD, "21.00"), null);

        assertThat(configuration.rateFor(ProductVatType.REDUCED).value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("rateFor returns the zero rate when the exemption is EXEMPT")
    void rateFor_returns_zero_rate_when_exempt() {
        TaxConfiguration configuration = TaxConfiguration.create(VatRegime.of("ES"), VatExemption.EXEMPT,
                ratesWith(ProductVatType.STANDARD, "21.00"), null);

        assertThat(configuration.rateFor(ProductVatType.STANDARD).value()).isEqualByComparingTo("0.00");
    }
}
