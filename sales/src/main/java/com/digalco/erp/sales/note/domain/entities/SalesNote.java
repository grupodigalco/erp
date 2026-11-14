package com.digalco.erp.sales.note.domain.entities;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SalesNote {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final SalesNoteId id;
    private final BillingSeries series;
    private final DocumentDates dates;
    private final References references;
    private final SalesCustomer customer;
    private final Optional<AgentName> commercialAgent;
    private final PaymentMethod paymentMethod;
    private final BillingType billingType;
    private final TaxConfiguration taxConfiguration;
    private final DocumentTotals totals;
    private final ShippingDetails shippingDetails;
    private final DocumentObservations observations;
    private final DocumentCurrency currency;
    private final List<SalesNoteLine> lines;

    public SalesNote(SalesNoteId id,
                     BillingSeries series,
                     DocumentDates dates,
                     References references,
                     SalesCustomer customer,
                     Optional<AgentName> commercialAgent,
                     PaymentMethod paymentMethod,
                     BillingType billingType,
                     TaxConfiguration taxConfiguration,
                     DocumentTotals totals,
                     ShippingDetails shippingDetails,
                     DocumentObservations observations,
                     DocumentCurrency currency,
                     List<SalesNoteLine> lines) {
        this.id = id;
        this.series = series;
        this.dates = dates;
        this.references = references;
        this.customer = customer;
        this.commercialAgent = commercialAgent == null ? Optional.empty() : commercialAgent;
        this.paymentMethod = paymentMethod;
        this.billingType = billingType;
        this.taxConfiguration = taxConfiguration;
        this.totals = totals;
        this.shippingDetails = shippingDetails;
        this.observations = observations;
        this.currency = currency;
        this.lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public static SalesNote create(SalesNoteId id,
                                   BillingSeries series,
                                   DocumentDates dates,
                                   References references,
                                   SalesCustomer customer,
                                   AgentName commercialAgent,
                                   PaymentMethod paymentMethod,
                                   BillingType billingType,
                                   TaxConfiguration taxConfiguration,
                                   DocumentTotals totals,
                                   ShippingDetails shippingDetails,
                                   DocumentObservations observations,
                                   DocumentCurrency currency,
                                   List<SalesNoteLine> lines) {
        requireNonNull(id, "id");
        requireNonNull(series, "series");
        requireNonNull(dates, "dates");
        requireNonNull(references, "references");
        requireNonNull(observations, "observations");
        requireNonNull(customer, "customer");
        requireNonNull(taxConfiguration, "taxConfiguration");
        requireNonNull(currency, "currency");
        requireNonNull(totals, "totals");
        // ShippingDetails and Withholding do not know the document currency, so only the aggregate
        // can enforce that every amount of the header shares the document currency.
        if (shippingDetails != null) {
            requireDocumentCurrency(shippingDetails.freightCost(), currency, "shippingDetails.freightCost");
        }
        Withholding withholding = taxConfiguration.withholding();
        if (withholding != null) {
            requireDocumentCurrency(withholding.base(), currency, "taxConfiguration.withholding.base");
            requireDocumentCurrency(withholding.amount(), currency, "taxConfiguration.withholding.amount");
        }
        requireTotalsCurrency(totals, currency);
        requireWithholdingCoherence(totals, withholding);
        List<SalesNoteLine> noteLines = lines == null ? List.of() : List.copyOf(lines);
        requireAtLeastOneLine(noteLines);
        requireLineQuantitySigns(series, noteLines);
        requireLineHierarchy(noteLines);
        requireLineCurrencies(noteLines, currency);
        requirePackHeaderTotals(noteLines);
        requireTotalsCoherence(noteLines, totals, shippingDetails, currency);
        return new SalesNote(id, series, dates, references, customer,
                resolveCommercialAgent(commercialAgent), paymentMethod,
                billingType, taxConfiguration, totals, shippingDetails, observations, currency, noteLines);
    }

    // A bypass built legacy agent can carry a null or blank value, so the aggregate never trusts the
    // instance and normalizes it to an absent agent instead of rejecting the note.
    private static Optional<AgentName> resolveCommercialAgent(AgentName agent) {
        if (agent == null || agent.value() == null || agent.value().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(agent);
    }

    private static void requireTotalsCurrency(DocumentTotals totals, DocumentCurrency documentCurrency) {
        if (!totals.usesCurrency(documentCurrency.currency())) {
            throw new InvalidSalesNoteValueException("totals", documentCurrency.currency().name(),
                    "must use the document currency '" + documentCurrency.currency() + "'");
        }
    }

    private static void requireWithholdingCoherence(DocumentTotals totals, Withholding withholding) {
        Amount totalsWithholding = totals.withholdingAmount();
        if (totalsWithholding == null) {
            throw new InvalidSalesNoteValueException("totals.withholdingAmount", null, "must not be null");
        }
        if (withholding == null || withholding.amount() == null) {
            if (totalsWithholding.value().signum() != 0) {
                throw new InvalidSalesNoteValueException("totals.withholdingAmount",
                        totalsWithholding.value().toPlainString(),
                        "must be zero because the tax configuration applies no withholding");
            }
            return;
        }
        if (totalsWithholding.value().compareTo(withholding.amount().value()) != 0) {
            throw new InvalidSalesNoteValueException("totals.withholdingAmount",
                    totalsWithholding.value().toPlainString(),
                    "must match the tax configuration withholding amount '"
                            + withholding.amount().value().toPlainString() + "'");
        }
    }

    private static void requireDocumentCurrency(Amount amount, DocumentCurrency documentCurrency,
                                                String fieldName) {
        if (amount == null) {
            return;
        }
        if (!documentCurrency.matches(amount)) {
            throw new InvalidSalesNoteValueException(fieldName, String.valueOf(amount.currency()),
                    "must use the document currency '" + documentCurrency.currency() + "'");
        }
    }

    // A sales note without lines carries no commercial content, so the write path rejects it.
    // The bypass constructor keeps tolerating an empty line list, because the rehydration path
    // builds the header before its lines are loaded.
    private static void requireAtLeastOneLine(List<SalesNoteLine> lines) {
        if (lines.isEmpty()) {
            throw new InvalidSalesNoteValueException("lines", "0", "must contain at least one line");
        }
    }

    // The sign of a line quantity is a property of the document, not of the line: only a rectifying
    // note carries a negative quantity, so the rule belongs to the aggregate and not to the value
    // object (ADR-054). The bypass constructor does not enforce it, so a legacy row stays loadable.
    private static void requireLineQuantitySigns(BillingSeries series, List<SalesNoteLine> lines) {
        if (series == BillingSeries.RECTIFYING) {
            return;
        }
        for (SalesNoteLine line : lines) {
            Quantity quantity = line.quantity();
            if (quantity == null || quantity.value() == null || quantity.value().signum() >= 0) {
                continue;
            }
            throw new InvalidSalesNoteValueException("lines", quantity.value().toPlainString(),
                    "must not be negative because the billing series '" + series.name()
                            + "' is not a rectifying series");
        }
    }

    // The hierarchy invariants A1 to A9 are cross line rules, so they belong to the aggregate and
    // not to a single line.
    private static void requireLineHierarchy(List<SalesNoteLine> lines) {
        Map<LineNumber, SalesNoteLine> byLineNumber = new HashMap<>();
        for (SalesNoteLine line : lines) {
            LineNumber lineNumber = line.lineNumber();
            if (lineNumber == null) {
                throw new InvalidSalesNoteValueException("lines", null, "must expose a line number");
            }
            if (byLineNumber.put(lineNumber, line) != null) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(lineNumber.value()),
                        "duplicated line number");
            }
        }
        for (SalesNoteLine line : lines) {
            requireLineParents(line, byLineNumber);
        }
        requirePacks(lines);
    }

    private static void requireLineParents(SalesNoteLine line, Map<LineNumber, SalesNoteLine> byLineNumber) {
        LineNumber parentLineNumber = line.parentLineNumber().orElse(null);
        LineRole role = line.role();
        if (role == LineRole.PACK_HEADER) {
            if (parentLineNumber != null) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(line.lineNumber().value()),
                        "a pack header must not have a parent line number");
            }
            return;
        }
        if (parentLineNumber == null) {
            return;
        }
        SalesNoteLine parent = byLineNumber.get(parentLineNumber);
        if (parent == null) {
            throw new InvalidSalesNoteValueException("lines", String.valueOf(parentLineNumber.value()),
                    "orphan line: the parent line does not exist");
        }
        if (parentLineNumber.value() >= line.lineNumber().value()) {
            throw new InvalidSalesNoteValueException("lines", String.valueOf(parentLineNumber.value()),
                    "the parent line number must be lower than the line number");
        }
        if (role == LineRole.PACK_COMPONENT && parent.role() != LineRole.PACK_HEADER) {
            throw new InvalidSalesNoteValueException("lines", String.valueOf(parentLineNumber.value()),
                    "the parent of a pack component must be a pack header");
        }
        if ((role == LineRole.WORKSHOP_EXTENSION || role == LineRole.WARRANTY_EXTENSION)
                && parent.role() != LineRole.STANDALONE && parent.role() != LineRole.PACK_COMPONENT) {
            throw new InvalidSalesNoteValueException("lines", String.valueOf(parentLineNumber.value()),
                    "the parent of an extension must be a standalone line or a pack component");
        }
    }

    private static void requirePacks(List<SalesNoteLine> lines) {
        for (SalesNoteLine header : lines) {
            if (header.role() != LineRole.PACK_HEADER) {
                continue;
            }
            List<SalesNoteLine> components = new ArrayList<>();
            for (SalesNoteLine line : lines) {
                if (line.role() == LineRole.PACK_COMPONENT
                        && line.parentLineNumber().map(header.lineNumber()::equals).orElse(false)) {
                    components.add(line);
                }
            }
            if (components.isEmpty()) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(header.lineNumber().value()),
                        "a pack header requires at least one pack component");
            }
            List<SalesNoteLine> mainComponents = components.stream().filter(SalesNoteLine::isMainComponent)
                    .toList();
            if (mainComponents.size() != 1) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(header.lineNumber().value()),
                        "a pack header requires exactly one main component");
            }
            LineNumber firstComponent = components.stream().map(SalesNoteLine::lineNumber)
                    .min(LineNumber::compareTo).orElseThrow();
            if (!mainComponents.get(0).lineNumber().equals(firstComponent)) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(firstComponent.value()),
                        "the main component of a pack must be the first line of the pack");
            }
        }
    }

    private static void requireLineCurrencies(List<SalesNoteLine> lines, DocumentCurrency documentCurrency) {
        for (SalesNoteLine line : lines) {
            Amount lineTotal = line.lineTotal();
            if (lineTotal == null) {
                continue;
            }
            if (!documentCurrency.matches(lineTotal)) {
                throw new InvalidSalesNoteValueException("lines", String.valueOf(lineTotal.currency()),
                        "must use the document currency '" + documentCurrency.currency() + "'");
            }
        }
    }

    // A pack header is a container, so it never carries an amount of its own.
    private static void requirePackHeaderTotals(List<SalesNoteLine> lines) {
        for (SalesNoteLine line : lines) {
            if (line.role() != LineRole.PACK_HEADER) {
                continue;
            }
            Amount lineTotal = line.lineTotal();
            if (lineTotal != null && lineTotal.value().signum() != 0) {
                throw new InvalidSalesNoteValueException("lines", lineTotal.value().toPlainString(),
                        "a pack header must have a zero line total");
            }
        }
    }

    // The taxable base of the breakdown must be explained by the sum of the lines, plus or minus
    // the freight cost when the document configured one (D9).
    private static void requireTotalsCoherence(List<SalesNoteLine> lines, DocumentTotals totals,
                                               ShippingDetails shippingDetails, DocumentCurrency currency) {
        Map<ProductVatType, BigDecimal> lineSums = new LinkedHashMap<>();
        for (SalesNoteLine line : lines) {
            Amount lineTotal = line.lineTotal();
            if (lineTotal == null) {
                continue;
            }
            lineSums.merge(line.vatType(), lineTotal.value(), BigDecimal::add);
        }
        Map<ProductVatType, BigDecimal> baseSums = new LinkedHashMap<>();
        List<VatBreakdownLine> breakdown = totals.breakdown() == null ? List.of() : totals.breakdown();
        for (VatBreakdownLine line : breakdown) {
            baseSums.merge(line.vatType(), line.taxableBase().value(), BigDecimal::add);
        }
        for (ProductVatType vatType : lineSums.keySet()) {
            if (!baseSums.containsKey(vatType)) {
                baseSums.put(vatType, ZERO);
            }
        }
        for (Map.Entry<ProductVatType, BigDecimal> entry : baseSums.entrySet()) {
            BigDecimal lineSum = lineSums.getOrDefault(entry.getKey(), ZERO);
            BigDecimal base = entry.getValue();
            if (base.compareTo(lineSum) == 0) {
                continue;
            }
            if (!isFreightDifference(base.subtract(lineSum), shippingDetails, entry.getKey())) {
                throw new InvalidSalesNoteValueException("lines", base.toPlainString(),
                        "does not match the sum of the line totals '" + lineSum.toPlainString() + "'");
            }
        }
    }

    private static boolean isFreightDifference(BigDecimal difference, ShippingDetails shippingDetails,
                                                ProductVatType vatType) {
        if (shippingDetails == null) {
            return false;
        }
        Amount freightCost = shippingDetails.freightCost();
        if (freightCost == null) {
            return false;
        }
        if (!shippingDetails.freightVatType().equals(vatType)) {
            return false;
        }
        return difference.abs().compareTo(freightCost.value()) == 0;
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidSalesNoteException(fieldName);
        }
        return value;
    }

    public SalesNoteId id() {
        return id;
    }

    public BillingSeries series() {
        return series;
    }

    public DocumentDates dates() {
        return dates;
    }

    public References references() {
        return references;
    }

    public SalesCustomer customer() {
        return customer;
    }

    public Optional<AgentName> commercialAgent() {
        return commercialAgent;
    }

    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    public BillingType billingType() {
        return billingType;
    }

    public TaxConfiguration taxConfiguration() {
        return taxConfiguration;
    }

    public DocumentTotals totals() {
        return totals;
    }

    public ShippingDetails shippingDetails() {
        return shippingDetails;
    }

    public DocumentObservations observations() {
        return observations;
    }

    public DocumentCurrency currency() {
        return currency;
    }

    public List<SalesNoteLine> lines() {
        return lines;
    }

    // The billing series is an attribute of the row, never part of its identity: the ERP key is
    // (CAN, EJEALB, NUMALB), so the identity rests only on the exercise and the number.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SalesNote note)) {
            return false;
        }
        return id == null ? note.id == null : id.equals(note.id);
    }

    @Override
    public int hashCode() {
        return id == null ? 0 : id.hashCode();
    }

    @Override
    public String toString() {
        return "SalesNote{id=" + id
                + ", series=" + (series == null ? null : series.name())
                + ", customerCode=" + (customer == null || customer.code() == null ? null : customer.code().value())
                + ", orderDate=" + (dates == null || dates.orderDate() == null ? null : dates.orderDate().formatted())
                + ", currency=" + (currency == null ? null : currency.currency())
                + ", lines=" + (lines == null ? null : lines.size())
                + "}";
    }
}
