package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.shipping;

import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityShipping;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteShippingMapper (shipping columns -> ShippingDetails)")
class SalesNoteShippingMapperTest {

    @Test
    @DisplayName("a negative persisted PESO rehydrates the weight without throwing")
    void negative_peso_rehydrates_the_weight_without_throwing() {
        SalesNoteEntityShipping shipping = new SalesNoteEntityShipping();
        shipping.setPeso(new BigDecimal("-5.000000"));

        ShippingDetails details = SalesNoteShippingMapper.toDomain(shipping, null, Currency.EUR);

        assertThat(details.weight()).isNotNull();
        assertThat(details.weight().kilograms())
                .as("a legacy row with a negative weight is rehydrated verbatim — the read never throws")
                .isEqualByComparingTo("-5.000");
    }

    @Test
    @DisplayName("a negative persisted IMPPOR rehydrates the freight cost without throwing")
    void negative_imppor_rehydrates_the_freight_cost_without_throwing() {
        SalesNoteEntityShipping shipping = new SalesNoteEntityShipping();
        shipping.setImppor(new BigDecimal("-12.500000"));

        ShippingDetails details = SalesNoteShippingMapper.toDomain(shipping, null, Currency.EUR);

        assertThat(details.freightCost()).isNotNull();
        assertThat(details.freightCost().value())
                .as("a legacy row with a negative freight is rehydrated verbatim — the read never throws")
                .isEqualByComparingTo("-12.50");
    }
}
