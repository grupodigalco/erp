package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

public record TaxConfiguration(
        VatRegime vatRegime,
        VatExemption vatExemption,
        DocumentVatRates documentVatRates,
        Withholding withholding) {

    public TaxConfiguration {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static TaxConfiguration create(VatRegime vatRegime,
                                          VatExemption vatExemption,
                                          DocumentVatRates documentVatRates,
                                          Withholding withholding) {
        if (vatRegime == null) {
            throw new InvalidPurchaseNoteException("vatRegime");
        }
        if (vatExemption == null) {
            throw new InvalidPurchaseNoteException("vatExemption");
        }
        if (documentVatRates == null) {
            throw new InvalidPurchaseNoteException("documentVatRates");
        }
        return new TaxConfiguration(vatRegime, vatExemption, documentVatRates, withholding);
    }

    // The ERP-specific mapping from a VAT regime to an exemption lives in infrastructure, not here.
    public VatRate rateFor(ProductVatType vatType) {
        if (vatExemption == VatExemption.EXEMPT) {
            return VatRate.zero();
        }
        if (documentVatRates == null) {
            return VatRate.zero();
        }
        return documentVatRates.findRate(vatType).orElseGet(VatRate::zero);
    }
}
