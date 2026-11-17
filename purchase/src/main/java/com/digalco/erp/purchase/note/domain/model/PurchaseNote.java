package com.digalco.erp.purchase.note.domain.model;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseProvider;
import com.digalco.erp.purchase.note.domain.model.vo.References;
import com.digalco.erp.purchase.note.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PurchaseNote {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final PurchaseNoteId id;
    private final BillingSeries series;
    private final DocumentDates dates;
    private final References references;
    private final PurchaseProvider provider;
    private final Optional<AgentName> commercialAgent;
    private final PaymentMethod paymentMethod;
    private final BillingType billingType;
    private final TaxConfiguration taxConfiguration;
    private final DocumentTotals totals;
    private final ShippingDetails shippingDetails;
    private final DocumentObservations observations;
    private final DocumentCurrency currency;
    private final List<PurchaseNoteLine> lines;

    public PurchaseNote(PurchaseNoteId id,
                        BillingSeries series,
                        DocumentDates dates,
                        References references,
                        PurchaseProvider provider,
                        Optional<AgentName> commercialAgent,
                        PaymentMethod paymentMethod,
                        BillingType billingType,
                        TaxConfiguration taxConfiguration,
                        DocumentTotals totals,
                        ShippingDetails shippingDetails,
                        DocumentObservations observations,
                        DocumentCurrency currency,
                        List<PurchaseNoteLine> lines) {
        // Assignment only. No require(). See ADR-007.
        this.id = id;
        this.series = series;
        this.dates = dates;
        this.references = references;
        this.provider = provider;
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

    public static PurchaseNote create(PurchaseNoteId id,
                                      BillingSeries series,
                                      DocumentDates dates,
                                      References references,
                                      PurchaseProvider provider,
                                      AgentName commercialAgent,
                                      PaymentMethod paymentMethod,
                                      BillingType billingType,
                                      TaxConfiguration taxConfiguration,
                                      DocumentTotals totals,
                                      ShippingDetails shippingDetails,
                                      DocumentObservations observations,
                                      DocumentCurrency currency,
                                      List<PurchaseNoteLine> lines) {
        requireNonNull(id, "id");
        requireNonNull(series, "series");
        requireNonNull(dates, "dates");
        requireNonNull(references, "references");
        requireNonNull(observations, "observations");
        requireNonNull(provider, "provider");
        requireNonNull(taxConfiguration, "taxConfiguration");
        requireNonNull(currency, "currency");
        requireNonNull(totals, "totals");
        // ShippingDetails and Withholding do not know the document currency, so only the aggregate
        // can enforce that every amount of the header shares the currency of the document.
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
        List<PurchaseNoteLine> noteLines = lines == null ? List.of() : List.copyOf(lines);
        requireAtLeastOneLine(noteLines);
        requireLineQuantitySigns(series, noteLines);
        requireUniqueLineNumbers(noteLines);
        requireLineCurrencies(noteLines, currency);
        requireTotalsCoherence(noteLines, totals, shippingDetails, currency);
        return new PurchaseNote(id, series, dates, references, provider,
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
            throw new InvalidPurchaseNoteValueException("totals", documentCurrency.currency().name(),
                    "must use the document currency '" + documentCurrency.currency() + "'");
        }
    }

    private static void requireWithholdingCoherence(DocumentTotals totals, Withholding withholding) {
        Amount totalsWithholding = totals.withholdingAmount();
        if (totalsWithholding == null) {
            throw new InvalidPurchaseNoteValueException("totals.withholdingAmount", null, "must not be null");
        }
        if (withholding == null || withholding.amount() == null) {
            if (totalsWithholding.value().signum() != 0) {
                throw new InvalidPurchaseNoteValueException("totals.withholdingAmount",
                        totalsWithholding.value().toPlainString(),
                        "must be zero because the tax configuration applies no withholding");
            }
            return;
        }
        if (totalsWithholding.value().compareTo(withholding.amount().value()) != 0) {
            throw new InvalidPurchaseNoteValueException("totals.withholdingAmount",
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
            throw new InvalidPurchaseNoteValueException(fieldName, String.valueOf(amount.currency()),
                    "must use the document currency '" + documentCurrency.currency() + "'");
        }
    }

    // A purchase note without lines carries no commercial content, so the write path rejects it.
    // The bypass constructor keeps tolerating an empty line list, because the rehydration path
    // builds the header before its lines are loaded.
    private static void requireAtLeastOneLine(List<PurchaseNoteLine> lines) {
        if (lines.isEmpty()) {
            throw new InvalidPurchaseNoteValueException("lines", "0", "must contain at least one line");
        }
    }

    // The sign of a line quantity is a property of the document, not of the line: only a rectifying
    // note carries a negative quantity, so the rule belongs to the aggregate and not to the value
    // object (ADR-054). The bypass constructor does not enforce it, so a legacy row stays loadable.
    private static void requireLineQuantitySigns(BillingSeries series, List<PurchaseNoteLine> lines) {
        if (series == BillingSeries.RECTIFYING) {
            return;
        }
        for (PurchaseNoteLine line : lines) {
            Quantity quantity = line.quantity();
            if (quantity == null || quantity.value() == null || quantity.value().signum() >= 0) {
                continue;
            }
            throw new InvalidPurchaseNoteValueException("lines", quantity.value().toPlainString(),
                    "must not be negative because the billing series '" + series.name()
                            + "' is not a rectifying series");
        }
    }

    // The lines of a purchase note are flat, so the only cross line rule is that two lines cannot
    // share the same line number.
    private static void requireUniqueLineNumbers(List<PurchaseNoteLine> lines) {
        Map<LineNumber, PurchaseNoteLine> byLineNumber = new HashMap<>();
        for (PurchaseNoteLine line : lines) {
            LineNumber lineNumber = line.lineNumber();
            if (lineNumber == null) {
                throw new InvalidPurchaseNoteValueException("lines", null, "must expose a line number");
            }
            if (byLineNumber.put(lineNumber, line) != null) {
                throw new InvalidPurchaseNoteValueException("lines", String.valueOf(lineNumber.value()),
                        "duplicated line number");
            }
        }
    }

    private static void requireLineCurrencies(List<PurchaseNoteLine> lines, DocumentCurrency documentCurrency) {
        for (PurchaseNoteLine line : lines) {
            Amount lineTotal = line.lineTotal();
            if (lineTotal == null) {
                continue;
            }
            if (!documentCurrency.matches(lineTotal)) {
                throw new InvalidPurchaseNoteValueException("lines", String.valueOf(lineTotal.currency()),
                        "must use the document currency '" + documentCurrency.currency() + "'");
            }
        }
    }

    // The taxable base of the breakdown must be explained by the sum of the lines, plus or minus
    // the freight cost when the document configured one.
    private static void requireTotalsCoherence(List<PurchaseNoteLine> lines, DocumentTotals totals,
                                               ShippingDetails shippingDetails, DocumentCurrency currency) {
        Map<ProductVatType, BigDecimal> lineSums = new LinkedHashMap<>();
        for (PurchaseNoteLine line : lines) {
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
                throw new InvalidPurchaseNoteValueException("lines", base.toPlainString(),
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
            throw new InvalidPurchaseNoteException(fieldName);
        }
        return value;
    }

    public PurchaseNoteId id() {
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

    public PurchaseProvider provider() {
        return provider;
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

    public List<PurchaseNoteLine> lines() {
        return lines;
    }

    // The billing series is an attribute of the row, never part of its identity: the ERP key is
    // (CAN, EJEALB, NUMALB), so the identity rests only on the exercise and the number.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PurchaseNote note)) {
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
        return "PurchaseNote{id=" + id
                + ", series=" + (series == null ? null : series.name())
                + ", providerCode=" + (provider == null || provider.code() == null ? null : provider.code().value())
                + ", orderDate=" + (dates == null || dates.orderDate() == null ? null : dates.orderDate().formatted())
                + ", currency=" + (currency == null ? null : currency.currency())
                + ", lines=" + (lines == null ? null : lines.size())
                + "}";
    }
}
