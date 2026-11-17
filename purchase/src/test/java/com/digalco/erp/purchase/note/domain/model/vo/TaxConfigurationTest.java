package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("TaxConfiguration value object")
class TaxConfigurationTest {

    @Test
    @DisplayName("the rate of a category is the one the document declares")
    void theRateOfACategoryIsTheOneTheDocumentDeclares() {
        TaxConfiguration configuration = TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                null);

        assertThat(configuration.rateFor(ProductVatType.STANDARD).value()).isEqualByComparingTo("21.00");
        assertThat(configuration.rateFor(ProductVatType.REDUCED).value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("an exempt document applies the zero rate to every category")
    void anExemptDocumentAppliesTheZeroRateToEveryCategory() {
        TaxConfiguration configuration = TaxConfiguration.create(VatRegime.of("R1"), VatExemption.EXEMPT,
                DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                null);

        assertThat(configuration.rateFor(ProductVatType.STANDARD).value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("an absent VAT regime is rejected")
    void anAbsentVatRegimeIsRejected() {
        assertThatThrownBy(() -> TaxConfiguration.create(null, VatExemption.NONE,
                DocumentVatRates.create(Map.of()), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("vatRegime");
    }

    @Test
    @DisplayName("an absent VAT exemption is rejected")
    void anAbsentVatExemptionIsRejected() {
        assertThatThrownBy(() -> TaxConfiguration.create(VatRegime.of("R1"), null,
                DocumentVatRates.create(Map.of()), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("vatExemption");
    }
}
