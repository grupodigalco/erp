package com.digalco.erp.purchase.note.infrastructure.erp.wingest;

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
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// Fixtures of the purchase note: the notes the adapter tests persist and reconcile.
public final class PurchaseNoteMother {

    public static final int EXERCISE = 26;

    public static final int NOTE_NUMBER = 100;

    public static final int PROVIDER_CODE = 42;

    // The domain carries the NAME of the payment method; the catalogue row that carries that
    // name holds the CODE, and the code is what the FORPAG column stores.
    public static final String PAYMENT_METHOD_NAME = "Contado";

    public static final String PAYMENT_METHOD_CODE = "C1";

    public static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    private PurchaseNoteMother() {
    }

    public static PurchaseNote aNote() {
        return aNoteWithPaymentMethod(PAYMENT_METHOD_NAME);
    }

    // A note with its own number and its own issue date, used by the tests of the repository.
    public static PurchaseNote aNote(int number, LocalDate issueDate) {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(number)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(issueDate), Date.of(issueDate), Date.of(issueDate)),
                References.empty(),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                null,
                PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                DocumentTotals.create(amount("30.00"), amount("6.30"), amount("0.00"), amount("36.30"),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("30.00"), amount("6.30"),
                                amount("36.30")))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(aLine(1, "ART-1", "2.000", "15.00", "10.00", "raw material")));
    }

    public static PurchaseNote aNoteWithAnOversizedPaymentMethod() {
        return aNoteWithPaymentMethod("ABC");
    }

    private static PurchaseNote aNoteWithPaymentMethod(String paymentMethod) {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.empty(),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                null,
                PaymentMethod.create(PaymentMethodName.create(paymentMethod), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                DocumentTotals.create(amount("50.00"), amount("10.50"), amount("0.00"), amount("60.50"),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("50.00"), amount("10.50"),
                                amount("60.50")))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(
                        aLine(1, "ART-1", "2.000", "15.00", "10.00", "raw material"),
                        aLine(2, "ART-2", "1.000", "20.00", "20.00", null)));
    }

    // A note that carries every comparable block of the header: the commercial agent, the
    // shipping with its freight cost, the order reference, the observations and a line with a
    // percentage discount and its serial numbers.
    public static PurchaseNote aRichNote() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.create(NoteReference.create("ORDER-1"), null, null),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                AgentName.create("digalco"),
                PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                DocumentTotals.create(amount("50.00"), amount("10.50"), amount("0.00"), amount("60.50"),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("50.00"), amount("10.50"),
                                amount("60.50")))),
                ShippingDetails.create(TransportType.DUE,
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")),
                        Weight.create(new BigDecimal("12.500")),
                        Tracking.create("TRK-1", "https://tracking.example/1"),
                        amount("3.00")),
                DocumentObservations.create(ObservationText.create("public note"),
                        ObservationText.create("internal note")),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(
                        aDiscountedLine(1, "ART-1", "2", "15.00", "10.00", "raw material",
                                List.of("SN-2", "SN-1")),
                        aLine(2, "ART-2", "1.000", "20.00", "20.00", null)));
    }

    // A note with the withholding of IRPF and two VAT brackets: the tramo 1 holds the standard
    // rate and the tramo 2 the reduced one.
    public static PurchaseNote aNoteWithWithholding() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.empty(),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                null,
                PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(
                                ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                                ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00")))),
                        Withholding.create(WithholdingRate.of(new BigDecimal("15.00")),
                                amount("100.00"), amount("15.00"))),
                DocumentTotals.create(amount("150.00"), amount("26.00"), amount("15.00"), amount("161.00"),
                        List.of(
                                VatBreakdownLine.create(ProductVatType.STANDARD,
                                        VatRate.create(new BigDecimal("21.00")), amount("100.00"),
                                        amount("21.00"), amount("121.00")),
                                VatBreakdownLine.create(ProductVatType.REDUCED,
                                        VatRate.create(new BigDecimal("10.00")), amount("50.00"),
                                        amount("5.00"), amount("55.00")))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(
                        aTypedLine(1, "ART-1", "1.000", "100.00", "80.00", ProductVatType.STANDARD, "21.00"),
                        aTypedLine(2, "ART-2", "1.000", "50.00", "40.00", ProductVatType.REDUCED, "10.00")));
    }

    // A note in a currency other than the euro: the amounts of the document travel in the "div"
    // columns and the base currency columns hold the converted amount.
    public static PurchaseNote aNoteInDollars() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.empty(),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                null,
                PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                DocumentTotals.create(dollarAmount("30.00"), dollarAmount("6.30"), dollarAmount("0.00"),
                        dollarAmount("36.30"),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), dollarAmount("30.00"),
                                dollarAmount("6.30"), dollarAmount("36.30")))),
                ShippingDetails.create(TransportType.PAID,
                        Carrier.create(Code.create(9), ShippingServiceName.create("DHL")),
                        Weight.create(new BigDecimal("3.250")),
                        Tracking.create("TRK-USD", null),
                        null),
                DocumentObservations.empty(),
                DocumentCurrency.create(Currency.USD, new BigDecimal("1.25")),
                List.of(aDollarLine(1, "ART-1", "2.000", "15.00", "10.00", ProductVatType.STANDARD)));
    }

    public static PurchaseNote aNoteWithASingleLine() {
        return PurchaseNote.create(
                PurchaseNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.empty(),
                PurchaseProvider.create(Code.create(PROVIDER_CODE), TradeName.create("Proveedor Uno")),
                null,
                PaymentMethod.create(PaymentMethodName.create(PAYMENT_METHOD_NAME), null, null, null),
                null,
                TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                DocumentTotals.create(amount("30.00"), amount("6.30"), amount("0.00"), amount("36.30"),
                        List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")), amount("30.00"), amount("6.30"),
                                amount("36.30")))),
                null,
                DocumentObservations.empty(),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(aLine(1, "ART-1", "2.000", "15.00", "10.00", "raw material")));
    }

    private static PurchaseNoteLine aLine(int lineNumber, String sku, String quantity, String unitPrice,
                                           String unitCost, String description) {
        return aPricedLine(lineNumber, sku, quantity, unitPrice, unitCost, description, Currency.EUR,
                ProductVatType.STANDARD, "21.00", LineDiscount.none(), List.of());
    }

    // A line with a percentage discount and its serial numbers: the discount is a cascade of a
    // single step and the serial numbers are one per unit of the line.
    private static PurchaseNoteLine aDiscountedLine(int lineNumber, String sku, String quantity,
                                                     String unitPrice, String unitCost, String description,
                                                     List<String> serialNumbers) {
        return aPricedLine(lineNumber, sku, quantity, unitPrice, unitCost, description, Currency.EUR,
                ProductVatType.STANDARD, "21.00",
                LineDiscount.percentageCascade(List.of(new BigDecimal("10.00"))), serialNumbers);
    }

    private static PurchaseNoteLine aTypedLine(int lineNumber, String sku, String quantity, String unitPrice,
                                                String unitCost, ProductVatType vatType, String vatRate) {
        return aPricedLine(lineNumber, sku, quantity, unitPrice, unitCost, null, Currency.EUR, vatType,
                vatRate, LineDiscount.none(), List.of());
    }

    private static PurchaseNoteLine aDollarLine(int lineNumber, String sku, String quantity, String unitPrice,
                                                 String unitCost, ProductVatType vatType) {
        return aPricedLine(lineNumber, sku, quantity, unitPrice, unitCost, null, Currency.USD, vatType,
                "21.00", LineDiscount.none(), List.of());
    }

    private static PurchaseNoteLine aPricedLine(int lineNumber, String sku, String quantity, String unitPrice,
                                                 String unitCost, String description, Currency currency,
                                                 ProductVatType vatType, String vatRate, LineDiscount discount,
                                                 List<String> serialNumbers) {
        Quantity lineQuantity = Quantity.create(new BigDecimal(quantity));
        List<SerialNumber> serials = serialNumbers.stream().map(SerialNumber::create).toList();
        return PurchaseNoteLine.create(LineNumber.create(lineNumber), ProductSku.create(sku),
                LineDescription.create(description == null ? "Producto " + lineNumber : description),
                Weight.create(new BigDecimal("1.500")), lineQuantity, WarrantyDays.create(-1),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency), discount,
                        lineQuantity),
                LineTaxInfo.create(vatType, VatRate.create(new BigDecimal(vatRate))),
                serials, List.of());
    }

    private static Amount amount(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    private static Amount dollarAmount(String value) {
        return amount(value, Currency.USD);
    }
}
