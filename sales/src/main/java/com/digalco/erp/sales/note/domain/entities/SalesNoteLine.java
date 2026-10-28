package com.digalco.erp.sales.note.domain.entities;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.TariffCode;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.util.Optional;

public final class SalesNoteLine {

    private final LineHierarchy hierarchy;
    private final ProductSku sku;
    private final LineDescription description;
    private final Weight weight;
    private final Optional<TariffCode> tariffCode;
    private final Quantity quantity;
    private final WarrantyCoverage warranty;
    private final LineCommercialPricing pricing;
    private final LineTaxInfo taxInfo;

    public SalesNoteLine(LineHierarchy hierarchy,
                         ProductSku sku,
                         LineDescription description,
                         Weight weight,
                         Optional<TariffCode> tariffCode,
                         Quantity quantity,
                         WarrantyCoverage warranty,
                         LineCommercialPricing pricing,
                         LineTaxInfo taxInfo) {
        // Assignment only. No require(). See ADR-007.
        this.hierarchy = hierarchy;
        this.sku = sku;
        this.description = description;
        this.weight = weight;
        this.tariffCode = tariffCode == null ? Optional.empty() : tariffCode;
        this.quantity = quantity;
        this.warranty = warranty;
        this.pricing = pricing;
        this.taxInfo = taxInfo;
    }

    public static SalesNoteLine create(LineHierarchy hierarchy,
                                       ProductSku sku,
                                       LineDescription description,
                                       Weight weight,
                                       TariffCode tariffCode,
                                       Quantity quantity,
                                       WarrantyCoverage warranty,
                                       LineCommercialPricing pricing,
                                       LineTaxInfo taxInfo) {
        if (hierarchy == null) {
            throw new InvalidSalesNoteException("line.hierarchy");
        }
        if (sku == null) {
            throw new InvalidSalesNoteException("line.sku");
        }
        if (description == null) {
            throw new InvalidSalesNoteException("line.description");
        }
        if (weight == null) {
            throw new InvalidSalesNoteException("line.weight");
        }
        if (quantity == null) {
            throw new InvalidSalesNoteException("line.quantity");
        }
        if (warranty == null) {
            throw new InvalidSalesNoteException("line.warranty");
        }
        if (pricing == null) {
            throw new InvalidSalesNoteException("line.pricing");
        }
        if (taxInfo == null) {
            throw new InvalidSalesNoteException("line.taxInfo");
        }
        return new SalesNoteLine(hierarchy, sku, description, weight, Optional.ofNullable(tariffCode), quantity,
                warranty, pricing, taxInfo);
    }

    public LineHierarchy hierarchy() {
        return hierarchy;
    }

    public ProductSku sku() {
        return sku;
    }

    public LineDescription description() {
        return description;
    }

    public Weight weight() {
        return weight;
    }

    public Optional<TariffCode> tariffCode() {
        return tariffCode;
    }

    public Quantity quantity() {
        return quantity;
    }

    public WarrantyCoverage warranty() {
        return warranty;
    }

    public LineCommercialPricing pricing() {
        return pricing;
    }

    public LineTaxInfo taxInfo() {
        return taxInfo;
    }

    // The delegated accessors tolerate null sub value objects so that the bypass path never
    // fails with a NullPointerException on a legacy row (ADR-007 read path).
    public LineNumber lineNumber() {
        return hierarchy == null ? null : hierarchy.lineNumber();
    }

    public LineRole role() {
        return hierarchy == null ? null : hierarchy.role();
    }

    public Optional<LineNumber> parentLineNumber() {
        return hierarchy == null ? Optional.empty() : hierarchy.parentLineNumber();
    }

    public boolean isMainComponent() {
        return hierarchy != null && hierarchy.isMainComponent();
    }

    public Amount lineTotal() {
        return pricing == null ? null : pricing.lineTotal();
    }

    public ProductVatType vatType() {
        return taxInfo == null ? null : taxInfo.vatType();
    }
}
