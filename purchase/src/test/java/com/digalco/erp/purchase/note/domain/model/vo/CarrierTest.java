package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Carrier value object")
class CarrierTest {

    @Test
    @DisplayName("the code of the carrier is mandatory")
    void theCodeOfTheCarrierIsMandatory() {
        assertThatThrownBy(() -> Carrier.create(null, ShippingServiceName.create("Seur")))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("carrier.code");
    }

    @Test
    @DisplayName("the name of the carrier is mandatory")
    void theNameOfTheCarrierIsMandatory() {
        assertThatThrownBy(() -> Carrier.create(Code.create(7), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("carrier.name");
    }
}
