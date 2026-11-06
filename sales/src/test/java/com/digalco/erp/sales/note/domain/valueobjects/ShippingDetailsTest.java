package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ShippingDetailsTest {

    private static Address address() {
        return Address.create("CALLE", "Main Street", "1", "2", "A", "Madrid", "28001", "Madrid",
                "ES", "Spain");
    }

    @Test
    @DisplayName("create with a transport type and a delivery address returns the shipping details")
    void create_with_transport_type_and_address_returns_shipping_details() {
        ShippingDetails details = ShippingDetails.create(TransportType.PAID, address(), null, null,
                null, null, null);

        assertThat(details.transportType()).isEqualTo(TransportType.PAID);
        assertThat(details.deliveryAddress()).isEqualTo(address());
    }

    @Test
    @DisplayName("create with a null transport type is rejected")
    void create_with_null_transport_type_is_rejected() {
        assertThatThrownBy(() -> ShippingDetails.create(null, address(), null, null, null, null, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("shippingDetails.transportType");
    }

    @Test
    @DisplayName("create with a null delivery address is rejected")
    void create_with_null_delivery_address_is_rejected() {
        assertThatThrownBy(() -> ShippingDetails.create(TransportType.PAID, null, null, null, null,
                null, null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("shippingDetails.deliveryAddress");
    }

    @Test
    @DisplayName("create accepts null optional sub value objects")
    void create_accepts_null_optional_sub_value_objects() {
        ShippingDetails details = ShippingDetails.create(TransportType.DUE, address(), null, null,
                null, null, null);

        assertThat(details.carrier()).isNull();
        assertThat(details.packageCount()).isNull();
        assertThat(details.weight()).isNull();
        assertThat(details.tracking()).isNull();
        assertThat(details.freightCost()).isNull();
    }

    @Test
    @DisplayName("freightVatType always returns the normal vat type")
    void freightVatType_always_returns_normal_vat_type() {
        ShippingDetails details = ShippingDetails.create(TransportType.PAID, address(), null, null,
                null, null, null);

        assertThat(details.freightVatType()).isEqualTo(ProductVatType.STANDARD);
    }
}
