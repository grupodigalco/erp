package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WithholdingTest {

    @Test
    @DisplayName("create with a rate and null base and amount returns the withholding")
    void create_with_rate_and_null_base_and_amount_returns_withholding() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), null, null);

        assertThat(withholding.rate().value()).isEqualByComparingTo("15.00");
        assertThat(withholding.base()).isNull();
        assertThat(withholding.amount()).isNull();
    }

    @Test
    @DisplayName("create with a base and an amount returns the withholding")
    void create_with_base_and_amount_returns_withholding() {
        Amount base = Amount.create(new BigDecimal("100.00"), Currency.EUR);
        Amount amount = Amount.create(new BigDecimal("15.00"), Currency.EUR);

        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), base, amount);

        assertThat(withholding.base()).isEqualTo(base);
        assertThat(withholding.amount()).isEqualTo(amount);
    }

    @Test
    @DisplayName("create with a null rate is rejected")
    void create_with_null_rate_is_rejected() {
        assertThatThrownBy(() -> Withholding.create(null, null, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("withholding.rate");
    }
}
