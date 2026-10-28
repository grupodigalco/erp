package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CarrierTest {

    @Test
    @DisplayName("create with a code and a name returns the carrier")
    void create_with_code_and_name_returns_carrier() {
        Carrier carrier = Carrier.create(Code.create(3), ShippingServiceName.create("SEUR"));

        assertThat(carrier.code().value()).isEqualTo(3);
        assertThat(carrier.name().value()).isEqualTo("SEUR");
    }

    @Test
    @DisplayName("create with a null code is rejected")
    void create_with_null_code_is_rejected() {
        assertThatThrownBy(() -> Carrier.create(null, ShippingServiceName.create("SEUR")))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("carrier.code");
    }

    @Test
    @DisplayName("create with a null name is rejected")
    void create_with_null_name_is_rejected() {
        assertThatThrownBy(() -> Carrier.create(Code.create(3), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("carrier.name");
    }
}
