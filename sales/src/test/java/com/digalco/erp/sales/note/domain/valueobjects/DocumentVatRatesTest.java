package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentVatRatesTest {

    @Test
    @DisplayName("create with a valid map returns the rates and findRate resolves them")
    void create_with_valid_map_returns_resolvable_rates() {
        Map<ProductVatType, VatRate> source = new LinkedHashMap<>();
        source.put(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")));
        source.put(ProductVatType.SPECIAL, VatRate.create(new BigDecimal("4.00")));

        DocumentVatRates rates = DocumentVatRates.create(source);

        assertThat(rates.findRate(ProductVatType.STANDARD)).contains(VatRate.create(new BigDecimal("21.00")));
        assertThat(rates.findRate(ProductVatType.SPECIAL)).contains(VatRate.create(new BigDecimal("4.00")));
    }

    @Test
    @DisplayName("findRate for an absent category returns an empty optional")
    void findRate_for_absent_category_returns_empty() {
        DocumentVatRates rates = DocumentVatRates.create(new LinkedHashMap<>());

        assertThat(rates.findRate(ProductVatType.REDUCED)).isEmpty();
    }

    @Test
    @DisplayName("create with a null rate in the map is rejected")
    void create_with_null_rate_in_map_is_rejected() {
        Map<ProductVatType, VatRate> source = new HashMap<>();
        source.put(ProductVatType.STANDARD, null);

        assertThatThrownBy(() -> DocumentVatRates.create(source))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("rate must not be null");
    }

    @Test
    @DisplayName("the created rates map is unmodifiable")
    void created_rates_map_is_unmodifiable() {
        DocumentVatRates rates = DocumentVatRates.create(new LinkedHashMap<>());

        assertThatThrownBy(() -> rates.rates().put(ProductVatType.STANDARD, VatRate.zero()))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
