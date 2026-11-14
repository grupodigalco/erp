package com.digalco.erp.sales.note.domain.entities;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.LineBatchAllocation;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class SalesNoteLine {

    private final LineHierarchy hierarchy;
    private final ProductSku sku;
    private final LineDescription description;
    private final Weight weight;
    private final Optional<IntrastatCode> intrastatCode;
    private final Quantity quantity;
    private final WarrantyCoverage warranty;
    private final LineCommercialPricing pricing;
    private final LineTaxInfo taxInfo;
    private final List<SerialNumber> serialNumbers;
    private final List<LineBatchAllocation> batches;

    public SalesNoteLine(LineHierarchy hierarchy,
                         ProductSku sku,
                         LineDescription description,
                         Weight weight,
                         Optional<IntrastatCode> intrastatCode,
                         Quantity quantity,
                         WarrantyCoverage warranty,
                         LineCommercialPricing pricing,
                         LineTaxInfo taxInfo,
                         List<SerialNumber> serialNumbers,
                         List<LineBatchAllocation> batches) {
        // Assignment only. No require(). See ADR-007.
        this.hierarchy = hierarchy;
        this.sku = sku;
        this.description = description;
        this.weight = weight;
        this.intrastatCode = intrastatCode == null ? Optional.empty() : intrastatCode;
        this.quantity = quantity;
        this.warranty = warranty;
        this.pricing = pricing;
        this.taxInfo = taxInfo;
        this.serialNumbers = serialNumbers == null ? List.of() : List.copyOf(serialNumbers);
        this.batches = batches == null ? List.of() : List.copyOf(batches);
    }

    public static SalesNoteLine create(LineHierarchy hierarchy,
                                       ProductSku sku,
                                       LineDescription description,
                                       Weight weight,
                                       IntrastatCode intrastatCode,
                                       Quantity quantity,
                                       WarrantyCoverage warranty,
                                       LineCommercialPricing pricing,
                                       LineTaxInfo taxInfo,
                                       List<SerialNumber> serialNumbers,
                                       List<LineBatchAllocation> batches) {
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
        List<SerialNumber> serialList = serialNumbers == null ? List.of() : List.copyOf(serialNumbers);
        List<LineBatchAllocation> batchList = batches == null ? List.of() : List.copyOf(batches);
        requireTraceabilityRules(hierarchy, quantity, serialList, batchList);
        return new SalesNoteLine(hierarchy, sku, description, weight, Optional.ofNullable(intrastatCode), quantity,
                warranty, pricing, taxInfo, serialList, batchList);
    }

    // A line is tracked either unit by unit (serial numbers) or by batch, never by both: the two
    // traceability models describe the same units with incompatible granularity.
    private static void requireTraceabilityRules(LineHierarchy hierarchy, Quantity quantity,
                                                 List<SerialNumber> serialNumbers,
                                                 List<LineBatchAllocation> batches) {
        if (!serialNumbers.isEmpty() && !batches.isEmpty()) {
            throw new InvalidSalesNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "a line cannot carry serial numbers and batch allocations at the same time");
        }
        requireTrackableRole(hierarchy, serialNumbers, batches);
        if (!serialNumbers.isEmpty()) {
            requireSerialNumbers(quantity, serialNumbers);
        }
        if (!batches.isEmpty()) {
            requireBatches(quantity, batches);
        }
    }

    // Only a standalone line or a pack component carries units to trace; a pack header groups
    // other lines and an extension line describes work or warranty, so neither owns units.
    private static void requireTrackableRole(LineHierarchy hierarchy, List<SerialNumber> serialNumbers,
                                             List<LineBatchAllocation> batches) {
        LineRole role = hierarchy.role();
        if (role != LineRole.PACK_HEADER && role != LineRole.WORKSHOP_EXTENSION
                && role != LineRole.WARRANTY_EXTENSION) {
            return;
        }
        if (!serialNumbers.isEmpty()) {
            throw new InvalidSalesNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "a " + role.name() + " line must not carry serial numbers");
        }
        if (!batches.isEmpty()) {
            throw new InvalidSalesNoteValueException("batches", String.valueOf(batches.size()),
                    "a " + role.name() + " line must not carry batch allocations");
        }
    }

    private static void requireSerialNumbers(Quantity quantity, List<SerialNumber> serialNumbers) {
        long distinct = serialNumbers.stream().map(SerialNumber::value).distinct().count();
        if (distinct != serialNumbers.size()) {
            throw new InvalidSalesNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "must not contain duplicates");
        }
        if (serialNumbers.size() != requiredUnitCount(quantity)) {
            throw new InvalidSalesNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "must contain exactly one serial number per unit of the line quantity");
        }
    }

    // A credit note carries a negative quantity but still one serial number per returned unit, so
    // the count is the absolute value; a fractional quantity has no whole unit to serialise.
    private static int requiredUnitCount(Quantity quantity) {
        try {
            return quantity.value().abs().intValueExact();
        } catch (ArithmeticException e) {
            throw new InvalidSalesNoteValueException("quantity", quantity.value().toPlainString(),
                    "must be a whole number to assign serial numbers");
        }
    }

    private static void requireBatches(Quantity quantity, List<LineBatchAllocation> batches) {
        long distinct = batches.stream().map(b -> b.batchNumber().value()).distinct().count();
        if (distinct != batches.size()) {
            throw new InvalidSalesNoteValueException("batches", String.valueOf(batches.size()),
                    "must not contain duplicate batch allocations");
        }
        BigDecimal allocated = BigDecimal.ZERO;
        for (LineBatchAllocation batch : batches) {
            allocated = allocated.add(batch.quantity().value());
        }
        if (allocated.compareTo(quantity.value()) != 0) {
            throw new InvalidSalesNoteValueException("batches", allocated.toPlainString(),
                    "must sum exactly to the line quantity");
        }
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

    public Optional<IntrastatCode> intrastatCode() {
        return intrastatCode;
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

    public List<SerialNumber> serialNumbers() {
        return serialNumbers;
    }

    public List<LineBatchAllocation> batches() {
        return batches;
    }

    public boolean hasSerialNumbers() {
        return !serialNumbers.isEmpty();
    }

    public boolean hasBatches() {
        return !batches.isEmpty();
    }

    public boolean isTracked() {
        return hasSerialNumbers() || hasBatches();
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
