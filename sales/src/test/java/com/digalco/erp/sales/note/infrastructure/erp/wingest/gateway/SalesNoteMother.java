package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// Builds a real sales note aggregate: the invariants of the aggregate are part of
// what the adapter test proves, so the aggregate is never mocked.
final class SalesNoteMother {

    static final int EXERCISE = 2026;

    static final int NOTE_NUMBER = 100;

    static final int HIERARCHICAL_NOTE_NUMBER = 101;

    static final int SERIAL_NOTE_NUMBER = 102;

    static final String FIRST_SERIAL_NUMBER = "GM0SBQHB";

    static final String SECOND_SERIAL_NUMBER = "GM0SB3AQ";

    static final String BASE_EQUIPMENT_SKU = "HP00156";

    static final String WORKSHOP_EXTENSION_SKU = "AMP00014";

    static final String WARRANTY_EXTENSION_SKU = "AMP00025";

    static final String PAYMENT_METHOD_NAME = "Transfer";

    static final String CANONICAL_PAYMENT_METHOD_CODE = "G0";

    static final String CANONICAL_PAYMENT_METHOD_NAME = "Recibo a la Vista";

    private static final int CUSTOMER_CODE = CustomerEntityMother.CANONICAL_CUSTOMER_CODE;

    private static final String CUSTOMER_TRADE_NAME = "GRUPO DIGALCO";

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);

    private static final LocalDate DELIVERY_DATE = LocalDate.of(2026, 3, 12);

    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 3, 1);

    private SalesNoteMother() {
    }

    static SalesNote aNote() {
        return aNote(BillingSeries.MAIN);
    }

    static SalesNote aNote(BillingSeries series) {
        return aNoteFor(EXERCISE, NOTE_NUMBER, series);
    }

    // The note of an exercise written with a given notation and a given number: the adapter
    // resolves the row whatever notation it was stored with.
    static SalesNote aNoteFor(int exercise, int noteNumber) {
        return aNoteFor(exercise, noteNumber, BillingSeries.MAIN);
    }

    static SalesNote aNoteFor(int exercise, int noteNumber, BillingSeries series) {
        Currency currency = Currency.EUR;
        SalesNoteLine first = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine second = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("200.00", currency),
                amount("31.00", currency),
                amount("0.00", currency),
                amount("231.00", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
        return assemble(exercise, noteNumber, series, totals, List.of(first, second));
    }

    static SalesNote aUsdNote() {
        Currency currency = Currency.USD;
        SalesNoteLine first = aLine(1, "125.00", "75.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine second = aLine(2, "37.50", "25.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("200.00", currency),
                amount("33.75", currency),
                amount("0.00", currency),
                amount("233.75", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "125.00", "26.25", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "75.00", "7.50", currency)));
        return assemble(EXERCISE, BillingSeries.MAIN, totals, List.of(first, second),
                DocumentCurrency.create(currency, new BigDecimal("1.25")));
    }

    // The note that keeps the two lines of aNote() but raises the price of the first one, so the
    // reconciliation has to rewrite the data of a line that survives.
    static SalesNote aNoteWithAMutatedFirstLine() {
        Currency currency = Currency.EUR;
        SalesNoteLine first = aLine(1, "120.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine second = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("220.00", currency),
                amount("35.20", currency),
                amount("0.00", currency),
                amount("255.20", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "120.00", "25.20", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
        return assemble(EXERCISE, BillingSeries.MAIN, totals, List.of(first, second));
    }

    // The note that drops the second line of aNote() and adds a third one, so the reconciliation
    // has to remove an absent line and reserve an identifier for the added one.
    static SalesNote aNoteWithTheSecondLineReplacedByAThirdOne() {
        Currency currency = Currency.EUR;
        SalesNoteLine first = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        SalesNoteLine third = aLine(3, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("200.00", currency),
                amount("31.00", currency),
                amount("0.00", currency),
                amount("231.00", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
        return assemble(EXERCISE, BillingSeries.MAIN, totals, List.of(first, third));
    }

    // The note whose first line carries two serial numbers and whose second line carries none: the
    // serial numbers of a line travel in the single SERIE column of albfacli.
    static SalesNote aNoteWithSerialNumbers() {
        Currency currency = Currency.EUR;
        SalesNoteLine first = aLineWithSerialNumbers(1, "100.00", "60.00", "2", ProductVatType.STANDARD, "21.00",
                currency, List.of(SerialNumber.create(FIRST_SERIAL_NUMBER),
                        SerialNumber.create(SECOND_SERIAL_NUMBER)));
        SalesNoteLine second = aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("300.00", currency),
                amount("52.00", currency),
                amount("0.00", currency),
                amount("352.00", currency),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "200.00", "42.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
        return assemble(EXERCISE, PAYMENT_METHOD_NAME, SERIAL_NOTE_NUMBER, BillingSeries.MAIN, totals,
                List.of(first, second), DocumentCurrency.euro());
    }

    static SalesNote aNoteWithASingleLine() {
        Currency currency = Currency.EUR;
        SalesNoteLine only = aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("100.00", currency),
                amount("21.00", currency),
                amount("0.00", currency),
                amount("121.00", currency),
                List.of(aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency)));
        return assemble(EXERCISE, BillingSeries.MAIN, totals, List.of(only));
    }

    // The hierarchical note of the bridge: a base equipment with a workshop extension (the disk
    // change) and a warranty extension, the three lines of a real delivery note.
    static SalesNote aNoteWithAHierarchicalEquipment() {
        Currency currency = Currency.EUR;
        SalesNoteLine baseEquipment = aHierarchicalLine(BASE_EQUIPMENT_SKU,
                "Ordenador HP 8000 Elite USDT Reacondicionado",
                LineHierarchy.standalone(LineNumber.create(1)), "1200.00", "800.00", currency);
        SalesNoteLine workshopExtension = aHierarchicalLine(WORKSHOP_EXTENSION_SKU,
                "Cambio a Disco SSD 480 Gb. Reacondicionado",
                LineHierarchy.workshopExtension(LineNumber.create(2), LineNumber.create(1)),
                "60.00", "20.00", currency);
        SalesNoteLine warrantyExtension = aHierarchicalLine(WARRANTY_EXTENSION_SKU,
                "Extensión Garantía a 2 años",
                LineHierarchy.warrantyExtension(LineNumber.create(3), LineNumber.create(1)),
                "90.00", "10.00", currency);
        DocumentTotals totals = DocumentTotals.create(
                amount("1350.00", currency),
                amount("283.50", currency),
                amount("0.00", currency),
                amount("1633.50", currency),
                List.of(aBreakdownLine(ProductVatType.STANDARD, "21.00", "1350.00", "283.50", currency)));
        return assemble(EXERCISE, CANONICAL_PAYMENT_METHOD_NAME, HIERARCHICAL_NOTE_NUMBER, BillingSeries.MAIN, totals,
                List.of(baseEquipment, workshopExtension, warrantyExtension), DocumentCurrency.euro());
    }

    private static SalesNote assemble(int exercise,
                                      int noteNumber,
                                      BillingSeries series,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines) {
        return assemble(exercise, PAYMENT_METHOD_NAME, noteNumber, series, totals, lines, DocumentCurrency.euro());
    }

    private static SalesNote assemble(int exercise,
                                      BillingSeries series,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines) {
        return assemble(exercise, series, totals, lines, DocumentCurrency.euro());
    }

    private static SalesNote assemble(int exercise,
                                      BillingSeries series,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines,
                                      DocumentCurrency currency) {
        return assemble(exercise, PAYMENT_METHOD_NAME, NOTE_NUMBER, series, totals, lines, currency);
    }

    private static SalesNote assemble(int exercise,
                                      String paymentMethodName,
                                      int noteNumber,
                                      BillingSeries series,
                                      DocumentTotals totals,
                                      List<SalesNoteLine> lines,
                                      DocumentCurrency currency) {
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                aVatRates(), null);
        return SalesNote.create(SalesNoteId.create(Exercise.create(exercise), NoteNumber.create(noteNumber)), series,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(DELIVERY_DATE), Date.of(ORDER_DATE)),
                References.create(NoteReference.create("ORDER-1"), NoteReference.create("12345"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create(CUSTOMER_TRADE_NAME)), null,
                PaymentMethod.create(PaymentMethodName.create(paymentMethodName), PaymentDays.of(List.of(10, 20)),
                        PaymentIntervalDays.create(30), NumberOfPayments.create(2)),
                BillingType.MONTHLY, taxConfiguration, totals, aShipping(),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                currency, lines);
    }

    private static DocumentVatRates aVatRates() {
        return DocumentVatRates.create(Map.of(
                ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00"))));
    }

    // The delivery postal code is the value Datom sent: the catalogue of the external ERP
    // canonicalizes it, so the code the writer persists is not the one of the payload.
    private static ShippingDetails aShipping() {
        return ShippingDetails.create(
                TransportType.PAID,
                Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "1501", "A Coruña", "ES", "España"),
                Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")),
                PackageCount.create(2),
                Weight.create(new BigDecimal("2.500")),
                Tracking.create("TRK-123", "https://tracking.example.com/1"),
                null);
    }

    private static SalesNoteLine aLine(int lineNumber,
                                       String unitPrice,
                                       String unitCost,
                                       String quantity,
                                       ProductVatType vatType,
                                       String vatRate,
                                       Currency currency) {
        return SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(lineNumber)),
                ProductSku.create("SKU-" + lineNumber),
                LineDescription.create("Description " + lineNumber),
                Weight.create(new BigDecimal("1.000")),
                null,
                Quantity.create(new BigDecimal(quantity)),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency),
                        LineDiscount.none(), Quantity.create(new BigDecimal(quantity))),
                LineTaxInfo.create(vatType, VatRate.create(new BigDecimal(vatRate))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithSerialNumbers(int lineNumber,
                                                        String unitPrice,
                                                        String unitCost,
                                                        String quantity,
                                                        ProductVatType vatType,
                                                        String vatRate,
                                                        Currency currency,
                                                        List<SerialNumber> serialNumbers) {
        return SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(lineNumber)),
                ProductSku.create("SKU-" + lineNumber),
                LineDescription.create("Description " + lineNumber),
                Weight.create(new BigDecimal("1.000")),
                null,
                Quantity.create(new BigDecimal(quantity)),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency),
                        LineDiscount.none(), Quantity.create(new BigDecimal(quantity))),
                LineTaxInfo.create(vatType, VatRate.create(new BigDecimal(vatRate))),
                serialNumbers,
                List.of());
    }

    private static SalesNoteLine aHierarchicalLine(String sku,
                                                   String description,
                                                   LineHierarchy hierarchy,
                                                   String unitPrice,
                                                   String unitCost,
                                                   Currency currency) {
        return SalesNoteLine.create(
                hierarchy,
                ProductSku.create(sku),
                LineDescription.create(description),
                Weight.create(new BigDecimal("1.000")),
                null,
                Quantity.create(BigDecimal.ONE),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount(unitCost, currency), amount(unitPrice, currency),
                        LineDiscount.none(), Quantity.create(BigDecimal.ONE)),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static VatBreakdownLine aBreakdownLine(ProductVatType vatType,
                                                    String percentage,
                                                    String taxableBase,
                                                    String taxAmount,
                                                    Currency currency) {
        return VatBreakdownLine.create(vatType, VatRate.create(new BigDecimal(percentage)),
                amount(taxableBase, currency), amount(taxAmount, currency),
                amount(new BigDecimal(taxableBase).add(new BigDecimal(taxAmount)).toPlainString(), currency));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }
}
