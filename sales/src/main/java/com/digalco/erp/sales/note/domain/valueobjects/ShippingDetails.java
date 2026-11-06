package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

public record ShippingDetails(
        TransportType transportType,
        Address deliveryAddress,
        Carrier carrier,
        PackageCount packageCount,
        Weight weight,
        Tracking tracking,
        Amount freightCost) {

    public ShippingDetails {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // carrier, packageCount, weight, tracking and freightCost are optional; a null freightCost means no manual freight cost.
    public static ShippingDetails create(TransportType transportType,
                                         Address deliveryAddress,
                                         Carrier carrier,
                                         PackageCount packageCount,
                                         Weight weight,
                                         Tracking tracking,
                                         Amount freightCost) {
        if (transportType == null) {
            throw new InvalidSalesNoteException("shippingDetails.transportType");
        }
        if (deliveryAddress == null) {
            throw new InvalidSalesNoteException("shippingDetails.deliveryAddress");
        }
        return new ShippingDetails(transportType, deliveryAddress, carrier, packageCount, weight,
                tracking, freightCost);
    }

    public ProductVatType freightVatType() {
        return ProductVatType.STANDARD;
    }
}
