package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.shipping;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityShipping;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteShippingMapper (shipping columns -> ShippingDetails)")
class SalesNoteShippingMapperTest {

    private static final String DOMAIN_POSTAL_CODE = "15010";

    private static final String CANONICAL_POSTAL_CODE = "08001";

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

    @Test
    @DisplayName("the canonical postal code of the projection is written to CODPOSENV")
    void to_entity_writes_the_canonical_postal_code_of_the_projection() {
        SalesNoteEntity entity = new SalesNoteEntity();

        SalesNoteShippingMapper.toEntity(entity, aNoteWithShipping(), aPostalCodeProjection());

        assertThat(entity.getShipping().getCodposenv())
                .as("the catalogue owns the canonical form of the postal code")
                .isEqualTo(CANONICAL_POSTAL_CODE);
    }

    @Test
    @DisplayName("the postal code of the domain is written to CODPOSENV when the catalogue resolves none")
    void to_entity_writes_the_domain_postal_code_without_a_projection() {
        SalesNoteEntity entity = new SalesNoteEntity();

        SalesNoteShippingMapper.toEntity(entity, aNoteWithShipping(), null);

        assertThat(entity.getShipping().getCodposenv()).isEqualTo(DOMAIN_POSTAL_CODE);
    }

    @Test
    @DisplayName("the update writes the canonical postal code of the projection to CODPOSENV")
    void update_entity_writes_the_canonical_postal_code_of_the_projection() {
        SalesNoteEntity entity = new SalesNoteEntity();

        SalesNoteShippingMapper.updateEntity(entity, aNoteWithShipping(), aPostalCodeProjection());

        assertThat(entity.getShipping().getCodposenv()).isEqualTo(CANONICAL_POSTAL_CODE);
    }

    @Test
    @DisplayName("the update of a note without shipping clears the postal code to the empty default")
    void update_entity_clears_the_postal_code_without_shipping() {
        SalesNoteEntity entity = new SalesNoteEntity();
        entity.getShipping().setCodposenv(DOMAIN_POSTAL_CODE);

        SalesNoteShippingMapper.updateEntity(entity, aNoteWithoutShipping(), aPostalCodeProjection());

        assertThat(entity.getShipping().getCodposenv()).isEmpty();
    }

    private static PostalCodeProjection aPostalCodeProjection() {
        return new PostalCodeProjection(CANONICAL_POSTAL_CODE, "Madrid", "Madrid", "España", "ES");
    }

    // The note only carries the shipping block: the mapper of the shipping reads nothing else.
    private static SalesNote aNoteWithShipping() {
        return aNote(ShippingDetails.create(
                TransportType.PAID,
                Address.create("CALLE", "Principal", "1", null, null, "A Coruña", DOMAIN_POSTAL_CODE,
                        "A Coruña", "ES", "España"),
                null, null, null, null, null));
    }

    private static SalesNote aNoteWithoutShipping() {
        return aNote(null);
    }

    private static SalesNote aNote(ShippingDetails shippingDetails) {
        return new SalesNote(null, null, null, null, null, null, null, null, null, null, shippingDetails,
                null, null, null);
    }
}
