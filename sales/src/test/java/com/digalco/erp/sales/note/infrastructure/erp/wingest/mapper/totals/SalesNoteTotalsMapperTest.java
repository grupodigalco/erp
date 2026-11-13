package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.totals;

import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTotals;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteTotalsMapper (totals columns -> DocumentTotals)")
class SalesNoteTotalsMapperTest {

    @Test
    @DisplayName("a negative persisted NETO and TOTFAC rehydrate the totals without throwing")
    void negative_neto_and_totfac_rehydrate_the_totals_without_throwing() {
        SalesNoteEntityTotals totals = new SalesNoteEntityTotals();
        totals.setNeto(new BigDecimal("-100.000000"));
        totals.setTotfac(new BigDecimal("-121.000000"));

        DocumentTotals rehydrated = SalesNoteTotalsMapper.toDomain(totals, null, null, Currency.EUR, null);

        assertThat(rehydrated.total()).isNotNull();
        assertThat(rehydrated.total().value())
                .as("a legacy row with a negative total is rehydrated verbatim — the read never throws")
                .isEqualByComparingTo("-121.00");
    }

    @Test
    @DisplayName("an out-of-range persisted TANIRPF rehydrates the withholding rate without throwing")
    void out_of_range_tanirpf_rehydrates_the_withholding_rate_without_throwing() {
        SalesNoteEntityTotals totals = new SalesNoteEntityTotals();
        totals.setTanirpf(new BigDecimal("150.00"));

        Withholding withholding = SalesNoteTotalsMapper.toDomainWithholding(totals, null, Currency.EUR);

        assertThat(withholding).isNotNull();
        assertThat(withholding.rate()).isNotNull();
        assertThat(withholding.rate().value())
                .as("a legacy row with a rate above 100 is rehydrated verbatim — the read never throws")
                .isEqualByComparingTo("150.00");
    }
}
