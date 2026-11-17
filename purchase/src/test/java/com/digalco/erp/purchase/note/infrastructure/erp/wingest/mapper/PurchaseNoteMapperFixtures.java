package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.Carrier;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.LineDiscount;
import com.digalco.erp.purchase.note.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.note.domain.model.vo.NoteReference;
import com.digalco.erp.purchase.note.domain.model.vo.ObservationText;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseProvider;
import com.digalco.erp.purchase.note.domain.model.vo.References;
import com.digalco.erp.purchase.note.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.note.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.Tracking;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.VatExemption;
import com.digalco.erp.purchase.note.domain.model.vo.VatRate;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// The coherent purchase notes the mapper tests build on. Every fixture is built with the
// validated factory of the aggregate, so a test that changes one value starts from a coherent
// document.
public final class PurchaseNoteMapperFixtures {

    public static final int EXERCISE = 2026;

    public static final int NOTE_NUMBER = 42;

    public static final int PROVIDER_CODE = 42;

    public static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    public static final LocalDate DELIVERY_DATE = LocalDate.of(2026, 3, 5);

    public static final LocalDate ORDER_DATE = LocalDate.of(2026, 2, 25);

    public static final String VAT_REGIME = "R1";

    public static final Currency USD = Currency.USD;

    public static final BigDecimal USD_RATE = new BigDecimal("1.25");

    private PurchaseNoteMapperFixtures() {
    }

    // The canonical note: one line, one VAT bracket, no withholding and no shipping.
    public static PurchaseNote aNote() {
        return aNote(Currency.EUR, null);
    }

    // The same note in a foreign currency: the exchange rate is the one the document carries.
    public static PurchaseNote aUsdNote() {
        return aNote(USD, USD_RATE);
    }

    private static PurchaseNote aNote(Currency currency, BigDecimal rate) {
        BigDecimal lineTotal = new BigDecimal("30.00");
        BigDecimal taxAmount = new BigDecimal("6.30");
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.empty(),
                provider(),
                null,
                null,
                null,
                taxConfiguration(),
                DocumentTotals.create(amount(lineTotal, currency), amount(taxAmount, currency),
                        amount("0.00", currency), amount("36.30", currency),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount(lineTotal, currency),
                                amount(taxAmount, currency), amount("36.30", currency)))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.create(currency, rate),
                List.of(aLine(currency, "2.000", "15.00", "10.00")));
    }

    // The note with the three references and the two observation texts of the document.
    public static PurchaseNote aNoteWithReferencesAndObservations() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.create(NoteReference.create("PED-2026-001"), null, null),
                provider(),
                null,
                null,
                null,
                taxConfiguration(),
                DocumentTotals.create(amount("30.00", Currency.EUR), amount("6.30", Currency.EUR),
                        amount("0.00", Currency.EUR), amount("36.30", Currency.EUR),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("30.00", Currency.EUR),
                                amount("6.30", Currency.EUR), amount("36.30", Currency.EUR)))),
                null,
                DocumentObservations.create(ObservationText.create("Observación pública"),
                        ObservationText.create("Observación interna")),
                DocumentCurrency.euro(),
                List.of(aLine(Currency.EUR, "2.000", "15.00", "10.00")));
    }

    // The note with the block of shipping: carrier, transport type, freight, weight and tracking.
    public static PurchaseNote aNoteWithShipping() {
        ShippingDetails shipping = ShippingDetails.create(
                com.digalco.erp.shared.domain.valueobjects.shipping.TransportType.PAID,
                new Carrier(Code.create(7), com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName.create("SEUR")),
                Weight.create(new BigDecimal("2.500")),
                Tracking.create("TRK-2026-001", null),
                amount("5.00", Currency.EUR));
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.empty(),
                provider(),
                null,
                null,
                null,
                taxConfiguration(),
                DocumentTotals.create(amount("35.00", Currency.EUR), amount("7.35", Currency.EUR),
                        amount("0.00", Currency.EUR), amount("42.35", Currency.EUR),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("35.00", Currency.EUR),
                                amount("7.35", Currency.EUR), amount("42.35", Currency.EUR)))),
                shipping,
                DocumentObservations.empty(),
                DocumentCurrency.euro(),
                List.of(aLine(Currency.EUR, "2.000", "15.00", "10.00")));
    }

    // The note with the commercial agent of the document.
    public static PurchaseNote aNoteWithAgent() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.empty(),
                provider(),
                AgentName.create("digalco"),
                null,
                null,
                taxConfiguration(),
                DocumentTotals.create(amount("30.00", Currency.EUR), amount("6.30", Currency.EUR),
                        amount("0.00", Currency.EUR), amount("36.30", Currency.EUR),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("30.00", Currency.EUR),
                                amount("6.30", Currency.EUR), amount("36.30", Currency.EUR)))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.euro(),
                List.of(aLine(Currency.EUR, "2.000", "15.00", "10.00")));
    }

    // The note with the withholding of the document: the rate, the base and the amount.
    public static PurchaseNote aNoteWithWithholding() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")),
                amount("100.00", Currency.EUR), amount("15.00", Currency.EUR));
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.empty(),
                provider(),
                null,
                null,
                null,
                TaxConfiguration.create(VatRegime.of(VAT_REGIME), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), withholding),
                DocumentTotals.create(amount("100.00", Currency.EUR), amount("21.00", Currency.EUR),
                        amount("15.00", Currency.EUR), amount("106.00", Currency.EUR),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("100.00", Currency.EUR),
                                amount("21.00", Currency.EUR), amount("121.00", Currency.EUR)))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.euro(),
                List.of(aLine(Currency.EUR, "1.000", "100.00", "80.00")));
    }

    // The note with a payment method that carries days, an interval and a number of payments.
    public static PurchaseNote aNoteWithPaymentConditions() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                dates(),
                References.empty(),
                provider(),
                null,
                PaymentMethod.create(PaymentMethodName.create("Contado"), null, null, null),
                null,
                taxConfiguration(),
                DocumentTotals.create(amount("30.00", Currency.EUR), amount("6.30", Currency.EUR),
                        amount("0.00", Currency.EUR), amount("36.30", Currency.EUR),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("30.00", Currency.EUR),
                                amount("6.30", Currency.EUR), amount("36.30", Currency.EUR)))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.euro(),
                List.of(aLine(Currency.EUR, "2.000", "15.00", "10.00")));
    }

    // The line with the serial numbers of the traceability.
    public static PurchaseNoteLine aLineWithSerialNumbers() {
        Quantity quantity = Quantity.create(new BigDecimal("2.000"));
        return PurchaseNoteLine.create(LineNumber.create(1), ProductSku.create("ART-1"),
                LineDescription.create("Producto 1"), Weight.create(new BigDecimal("1.500")),
                quantity, WarrantyDays.create(-1),
                LineCommercialPricing.create(amount("10.00", Currency.EUR), amount("15.00", Currency.EUR),
                        LineDiscount.none(), quantity),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(SerialNumber.create("SN-1"), SerialNumber.create("SN-2")), List.of());
    }

    public static DocumentDates dates() {
        return DocumentDates.create(Date.of(ISSUE_DATE), Date.of(DELIVERY_DATE), Date.of(ORDER_DATE));
    }

    public static PurchaseProvider provider() {
        return PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno"));
    }

    public static TaxConfiguration taxConfiguration() {
        return TaxConfiguration.create(VatRegime.of(VAT_REGIME), VatExemption.NONE,
                DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                        VatRate.create(new BigDecimal("21.00")))), null);
    }

    public static PurchaseNoteLine aLine(Currency currency, String quantity, String unitPrice,
                                         String unitCost) {
        Quantity lineQuantity = Quantity.create(new BigDecimal(quantity));
        return PurchaseNoteLine.create(LineNumber.create(1), ProductSku.create("ART-1"),
                LineDescription.create("Producto 1"), Weight.create(new BigDecimal("1.500")),
                lineQuantity, WarrantyDays.create(-1),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency),
                        LineDiscount.none(), lineQuantity),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(), List.of());
    }

    public static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    public static Amount amount(BigDecimal value, Currency currency) {
        return Amount.create(value, currency);
    }
}
