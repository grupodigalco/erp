package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

// The purchase header has no address columns and no package count column, so the block of the
// shipping of a purchase note carries neither of them (ADR-063).
public record ShippingDetails(
        TransportType transportType,
        Carrier carrier,
        Weight weight,
        Tracking tracking,
        Amount freightCost) {

    public ShippingDetails {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // carrier, weight, tracking and freightCost are optional; a null freightCost means no manual
    // freight cost.
    public static ShippingDetails create(TransportType transportType,
                                         Carrier carrier,
                                         Weight weight,
                                         Tracking tracking,
                                         Amount freightCost) {
        if (transportType == null) {
            throw new InvalidPurchaseNoteException("shippingDetails.transportType");
        }
        return new ShippingDetails(transportType, carrier, weight, tracking, freightCost);
    }

    public ProductVatType freightVatType() {
        return ProductVatType.STANDARD;
    }
}
