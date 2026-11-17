package com.digalco.erp.purchase.note.domain.model;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.vo.LineBatchAllocation;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.note.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.util.List;

// The line of a purchase note is flat: it has no hierarchy, no parent line and no pack role
// (ADR-063).
public final class PurchaseNoteLine {

    private final LineNumber lineNumber;
    private final ProductSku sku;
    private final LineDescription description;
    private final Weight weight;
    private final Quantity quantity;
    private final WarrantyDays warranty;
    private final LineCommercialPricing pricing;
    private final LineTaxInfo taxInfo;
    private final List<SerialNumber> serialNumbers;
    private final List<LineBatchAllocation> batches;

    public PurchaseNoteLine(LineNumber lineNumber,
                            ProductSku sku,
                            LineDescription description,
                            Weight weight,
                            Quantity quantity,
                            WarrantyDays warranty,
                            LineCommercialPricing pricing,
                            LineTaxInfo taxInfo,
                            List<SerialNumber> serialNumbers,
                            List<LineBatchAllocation> batches) {
        // Assignment only. No require(). See ADR-007.
        this.lineNumber = lineNumber;
        this.sku = sku;
        this.description = description;
        this.weight = weight;
        this.quantity = quantity;
        this.warranty = warranty;
        this.pricing = pricing;
        this.taxInfo = taxInfo;
        this.serialNumbers = serialNumbers == null ? List.of() : List.copyOf(serialNumbers);
        this.batches = batches == null ? List.of() : List.copyOf(batches);
    }

    public static PurchaseNoteLine create(LineNumber lineNumber,
                                          ProductSku sku,
                                          LineDescription description,
                                          Weight weight,
                                          Quantity quantity,
                                          WarrantyDays warranty,
                                          LineCommercialPricing pricing,
                                          LineTaxInfo taxInfo,
                                          List<SerialNumber> serialNumbers,
                                          List<LineBatchAllocation> batches) {
        if (lineNumber == null) {
            throw new InvalidPurchaseNoteException("line.lineNumber");
        }
        if (sku == null) {
            throw new InvalidPurchaseNoteException("line.sku");
        }
        if (description == null) {
            throw new InvalidPurchaseNoteException("line.description");
        }
        if (weight == null) {
            throw new InvalidPurchaseNoteException("line.weight");
        }
        if (quantity == null) {
            throw new InvalidPurchaseNoteException("line.quantity");
        }
        if (warranty == null) {
            throw new InvalidPurchaseNoteException("line.warranty");
        }
        if (pricing == null) {
            throw new InvalidPurchaseNoteException("line.pricing");
        }
        if (taxInfo == null) {
            throw new InvalidPurchaseNoteException("line.taxInfo");
        }
        List<SerialNumber> serialList = serialNumbers == null ? List.of() : List.copyOf(serialNumbers);
        List<LineBatchAllocation> batchList = batches == null ? List.of() : List.copyOf(batches);
        requireTraceabilityRules(quantity, serialList, batchList);
        return new PurchaseNoteLine(lineNumber, sku, description, weight, quantity, warranty, pricing, taxInfo,
                serialList, batchList);
    }

    // A line is tracked either unit by unit (serial numbers) or by batch, never by both: the two
    // traceability models describe the same units with incompatible granularity.
    private static void requireTraceabilityRules(Quantity quantity,
                                                 List<SerialNumber> serialNumbers,
                                                 List<LineBatchAllocation> batches) {
        if (!serialNumbers.isEmpty() && !batches.isEmpty()) {
            throw new InvalidPurchaseNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "a line cannot carry serial numbers and batch allocations at the same time");
        }
        if (!serialNumbers.isEmpty()) {
            requireSerialNumbers(quantity, serialNumbers);
        }
        if (!batches.isEmpty()) {
            requireBatches(quantity, batches);
        }
    }

    private static void requireSerialNumbers(Quantity quantity, List<SerialNumber> serialNumbers) {
        long distinct = serialNumbers.stream().map(SerialNumber::value).distinct().count();
        if (distinct != serialNumbers.size()) {
            throw new InvalidPurchaseNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "must not contain duplicates");
        }
        if (serialNumbers.size() != requiredUnitCount(quantity)) {
            throw new InvalidPurchaseNoteValueException("serialNumbers", String.valueOf(serialNumbers.size()),
                    "must contain exactly one serial number per unit of the line quantity");
        }
    }

    // A rectifying note carries a negative quantity but still one serial number per returned unit,
    // so the count is the absolute value; a fractional quantity has no whole unit to serialise.
    private static int requiredUnitCount(Quantity quantity) {
        try {
            return quantity.value().abs().intValueExact();
        } catch (ArithmeticException e) {
            throw new InvalidPurchaseNoteValueException("quantity", quantity.value().toPlainString(),
                    "must be a whole number to assign serial numbers");
        }
    }

    private static void requireBatches(Quantity quantity, List<LineBatchAllocation> batches) {
        long distinct = batches.stream().map(b -> b.batchNumber().value()).distinct().count();
        if (distinct != batches.size()) {
            throw new InvalidPurchaseNoteValueException("batches", String.valueOf(batches.size()),
                    "must not contain duplicate batch allocations");
        }
        BigDecimal allocated = BigDecimal.ZERO;
        for (LineBatchAllocation batch : batches) {
            allocated = allocated.add(batch.quantity().value());
        }
        if (allocated.compareTo(quantity.value()) != 0) {
            throw new InvalidPurchaseNoteValueException("batches", allocated.toPlainString(),
                    "must sum exactly to the line quantity");
        }
    }

    public LineNumber lineNumber() {
        return lineNumber;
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

    public Quantity quantity() {
        return quantity;
    }

    public WarrantyDays warranty() {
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
    public Amount lineTotal() {
        return pricing == null ? null : pricing.lineTotal();
    }

    public ProductVatType vatType() {
        return taxInfo == null ? null : taxInfo.vatType();
    }
}
