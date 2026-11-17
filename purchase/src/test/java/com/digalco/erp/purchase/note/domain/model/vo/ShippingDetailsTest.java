package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ShippingDetails value object")
class ShippingDetailsTest {

    @Test
    @DisplayName("the transport type is mandatory and the rest of the block is optional")
    void theTransportTypeIsMandatoryAndTheRestOfTheBlockIsOptional() {
        ShippingDetails details = ShippingDetails.create(TransportType.PAID, null, null, null, null);

        assertThat(details.transportType()).isEqualTo(TransportType.PAID);
        assertThat(details.carrier()).isNull();
        assertThat(details.freightCost()).isNull();
    }

    @Test
    @DisplayName("an absent transport type is rejected")
    void anAbsentTransportTypeIsRejected() {
        assertThatThrownBy(() -> ShippingDetails.create(null, null, null, null, null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("shippingDetails.transportType");
    }

    @Test
    @DisplayName("the freight is always taxed at the standard rate")
    void theFreightIsAlwaysTaxedAtTheStandardRate() {
        ShippingDetails details = ShippingDetails.create(TransportType.PAID, null, null, null,
                Amount.create(new BigDecimal("10.00"), Currency.EUR));

        assertThat(details.freightVatType()).isEqualTo(ProductVatType.STANDARD);
        assertThat(details.freightCost().value()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("the carrier of the shipment carries its code and its name")
    void theCarrierOfTheShipmentCarriesItsCodeAndItsName() {
        Carrier carrier = Carrier.create(Code.create(7), ShippingServiceName.create("Seur"));

        assertThat(carrier.code().value()).isEqualTo(7);
        assertThat(carrier.name().value()).isEqualTo("Seur");
    }
}
