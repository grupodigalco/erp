package com.digalco.erp.purchase.note.domain;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.LineDiscount;
import com.digalco.erp.purchase.note.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseProvider;
import com.digalco.erp.purchase.note.domain.model.vo.References;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.VatExemption;
import com.digalco.erp.purchase.note.domain.model.vo.VatRate;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The canonical purchase note the domain tests build on: one line, one VAT bracket and no
// withholding. Every fixture is built with the validated factories, so a test that changes one
// value starts from a coherent document.
public final class PurchaseNoteFixtures {

    public static final Currency CURRENCY = Currency.EUR;

    public static Amount amount(String value) {
        return Amount.create(new BigDecimal(value), CURRENCY);
    }

    public static PurchaseNoteId anId() {
        return PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(42));
    }

    public static DocumentDates someDates() {
        return DocumentDates.create(Date.of(LocalDate.of(2026, 3, 1)),
                Date.of(LocalDate.of(2026, 3, 5)), Date.of(LocalDate.of(2026, 2, 25)));
    }

    public static PurchaseProvider aProvider() {
        return PurchaseProvider.create(Code.create(42), TradeName.create("Proveedor Uno"));
    }

    public static TaxConfiguration aTaxConfiguration() {
        return TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                DocumentVatRates.create(java.util.Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                null);
    }

    public static LineTaxInfo aLineTaxInfo() {
        return LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")));
    }

    public static PurchaseNoteLine aLine() {
        return aLine(1, "ART-1", "2.000", "15.00", "10.00");
    }

    public static PurchaseNoteLine aLine(int lineNumber, String sku, String quantity,
                                         String unitPrice, String unitCost) {
        Quantity lineQuantity = Quantity.create(new BigDecimal(quantity));
        LineCommercialPricing pricing = LineCommercialPricing.create(amount(unitCost), amount(unitPrice),
                LineDiscount.none(), lineQuantity);
        return PurchaseNoteLine.create(LineNumber.create(lineNumber), ProductSku.create(sku),
                LineDescription.create("Producto " + lineNumber), Weight.create(new BigDecimal("1.500")),
                lineQuantity, WarrantyDays.create(-1), pricing, aLineTaxInfo(), List.of(), List.of());
    }

    public static VatBreakdownLine aBreakdownLine() {
        return VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                amount("30.00"), amount("6.30"), amount("36.30"));
    }

    public static DocumentTotals someTotals() {
        return DocumentTotals.create(amount("30.00"), amount("6.30"), amount("0.00"), amount("36.30"),
                List.of(aBreakdownLine()));
    }

    public static DocumentCurrency someCurrency() {
        return DocumentCurrency.create(CURRENCY, null);
    }

    public static PurchaseNote aNote() {
        return PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine()));
    }

    private PurchaseNoteFixtures() {
    }
}
