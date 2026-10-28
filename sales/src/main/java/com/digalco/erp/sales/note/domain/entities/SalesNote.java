package com.digalco.erp.sales.note.domain.entities;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;

import java.util.Objects;

public final class SalesNote {

    private final Exercise exercise;
    private final BillingSeries series;
    private final NoteNumber number;
    private final DocumentDates dates;
    private final References references;
    private final SalesCustomer customer;
    private final PaymentMethod paymentMethod;
    private final BillingType billingType;
    private final TaxConfiguration taxConfiguration;
    private final DocumentTotals totals;
    private final ShippingDetails shippingDetails;
    private final DocumentObservations observations;
    private final DocumentCurrency currency;

    public SalesNote(Exercise exercise,
                     BillingSeries series,
                     NoteNumber number,
                     DocumentDates dates,
                     References references,
                     SalesCustomer customer,
                     PaymentMethod paymentMethod,
                     BillingType billingType,
                     TaxConfiguration taxConfiguration,
                     DocumentTotals totals,
                     ShippingDetails shippingDetails,
                     DocumentObservations observations,
                     DocumentCurrency currency) {
        this.exercise = exercise;
        this.series = series;
        this.number = number;
        this.dates = dates;
        this.references = references;
        this.customer = customer;
        this.paymentMethod = paymentMethod;
        this.billingType = billingType;
        this.taxConfiguration = taxConfiguration;
        this.totals = totals;
        this.shippingDetails = shippingDetails;
        this.observations = observations;
        this.currency = currency;
    }

    public static SalesNote create(Exercise exercise,
                                   BillingSeries series,
                                   NoteNumber number,
                                   DocumentDates dates,
                                   References references,
                                   SalesCustomer customer,
                                   PaymentMethod paymentMethod,
                                   BillingType billingType,
                                   TaxConfiguration taxConfiguration,
                                   DocumentTotals totals,
                                   ShippingDetails shippingDetails,
                                   DocumentObservations observations,
                                   DocumentCurrency currency) {
        requireNonNull(exercise, "exercise");
        requireNonNull(series, "series");
        requireNonNull(number, "number");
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
        return new SalesNote(exercise, series, number, dates, references, customer, paymentMethod,
                billingType, taxConfiguration, totals, shippingDetails, observations, currency);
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

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidSalesNoteException(fieldName);
        }
        return value;
    }

    public Exercise exercise() {
        return exercise;
    }

    public BillingSeries series() {
        return series;
    }

    public NoteNumber number() {
        return number;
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

    @Override
    public boolean equals(Object o) {
        return o instanceof SalesNote other
                && Objects.equals(exercise, other.exercise)
                && Objects.equals(series, other.series)
                && Objects.equals(number, other.number);
    }

    @Override
    public int hashCode() {
        return Objects.hash(exercise, series, number);
    }

    @Override
    public String toString() {
        return "SalesNote{exercise=" + (exercise == null ? null : exercise.value())
                + ", series=" + (series == null ? null : series.code())
                + ", number=" + (number == null ? null : number.value())
                + ", customerCode=" + (customer == null || customer.code() == null ? null : customer.code().value())
                + ", orderDate=" + (dates == null || dates.orderDate() == null ? null : dates.orderDate().formatted())
                + ", currency=" + (currency == null ? null : currency.currency())
                + "}";
    }
}
