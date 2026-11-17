package com.digalco.erp.purchase.note.domain.model;

import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.aBreakdownLine;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.aLine;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.aLineTaxInfo;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.aProvider;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.aTaxConfiguration;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.amount;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.anId;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.someCurrency;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.someDates;
import static com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures.someTotals;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.LineDiscount;
import com.digalco.erp.purchase.note.domain.model.vo.References;
import com.digalco.erp.purchase.note.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.VatExemption;
import com.digalco.erp.purchase.note.domain.model.vo.VatRate;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNote aggregate")
class PurchaseNoteTest {

    private static PurchaseNote create(List<PurchaseNoteLine> lines) {
        return PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(), aProvider(),
                null, null, null, aTaxConfiguration(), someTotals(), null, DocumentObservations.empty(),
                someCurrency(), lines);
    }

    // The line carries a negative quantity, which is the sign of a rectifying note. Its pricing is
    // built with a positive quantity because the amount of a line is never negative.
    private static PurchaseNoteLine aNegativeLine() {
        Quantity negativeQuantity = Quantity.create(new BigDecimal("-2.000"));
        return PurchaseNoteLine.create(LineNumber.create(1), ProductSku.create("ART-1"),
                LineDescription.create("Abono"), Weight.create(new BigDecimal("1.500")),
                negativeQuantity, WarrantyDays.create(-1),
                LineCommercialPricing.create(amount("10.00"), amount("15.00"), LineDiscount.none(),
                        Quantity.create(new BigDecimal("2.000"))),
                aLineTaxInfo(), List.of(), List.of());
    }

    @Test
    @DisplayName("a note with one line is built")
    void aNoteWithOneLineIsBuilt() {
        PurchaseNote note = create(List.of(aLine()));

        assertThat(note.id()).isEqualTo(anId());
        assertThat(note.lines()).hasSize(1);
        assertThat(note.provider().code().value()).isEqualTo(42);
    }

    @Test
    @DisplayName("a note without lines is rejected")
    void aNoteWithoutLinesIsRejected() {
        assertThatThrownBy(() -> create(List.of()))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must contain at least one line");
    }

    @Test
    @DisplayName("the bypass constructor tolerates a note without lines")
    void theBypassConstructorToleratesANoteWithoutLines() {
        PurchaseNote note = new PurchaseNote(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of());

        assertThat(note.lines()).isEmpty();
    }

    @Test
    @DisplayName("an absent identity is rejected")
    void anAbsentIdentityIsRejected() {
        assertThatThrownBy(() -> PurchaseNote.create(null, BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("id");
    }

    @Test
    @DisplayName("an absent billing series is rejected")
    void anAbsentBillingSeriesIsRejected() {
        assertThatThrownBy(() -> PurchaseNote.create(anId(), null, someDates(), References.empty(), aProvider(),
                null, null, null, aTaxConfiguration(), someTotals(), null, DocumentObservations.empty(),
                someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("series");
    }

    @Test
    @DisplayName("the totals of the note must use the currency of the document")
    void theTotalsOfTheNoteMustUseTheCurrencyOfTheDocument() {
        DocumentTotals pounds = DocumentTotals.create(
                Amount.create(new BigDecimal("30.00"), Currency.GBP),
                Amount.create(new BigDecimal("6.30"), Currency.GBP),
                Amount.create(new BigDecimal("0.00"), Currency.GBP),
                Amount.create(new BigDecimal("36.30"), Currency.GBP),
                List.of(VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        Amount.create(new BigDecimal("30.00"), Currency.GBP),
                        Amount.create(new BigDecimal("6.30"), Currency.GBP),
                        Amount.create(new BigDecimal("36.30"), Currency.GBP))));

        assertThatThrownBy(() -> PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), pounds, null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must use the document currency");
    }

    @Test
    @DisplayName("the freight cost of the note must use the currency of the document")
    void theFreightCostOfTheNoteMustUseTheCurrencyOfTheDocument() {
        ShippingDetails shipping = ShippingDetails.create(TransportType.PAID, null, null, null,
                Amount.create(new BigDecimal("10.00"), Currency.GBP));

        assertThatThrownBy(() -> PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), shipping,
                DocumentObservations.empty(), someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("shippingDetails.freightCost");
    }

    @Test
    @DisplayName("the withholding of the note must be zero when the tax configuration applies none")
    void theWithholdingOfTheNoteMustBeZeroWhenTheTaxConfigurationAppliesNone() {
        DocumentTotals withWithholding = DocumentTotals.create(amount("30.00"), amount("6.30"), amount("5.00"),
                amount("31.30"), List.of(aBreakdownLine()));

        assertThatThrownBy(() -> PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), withWithholding, null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must be zero because the tax configuration applies no withholding");
    }

    @Test
    @DisplayName("the withholding of the totals must match the withholding of the tax configuration")
    void theWithholdingOfTheTotalsMustMatchTheWithholdingOfTheTaxConfiguration() {
        TaxConfiguration withWithholding = TaxConfiguration.create(VatRegime.of("R1"), VatExemption.NONE,
                DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), amount("30.00"), amount("4.50")));
        DocumentTotals totals = DocumentTotals.create(amount("30.00"), amount("6.30"), amount("4.50"),
                amount("31.80"), List.of(aBreakdownLine()));

        PurchaseNote note = PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, withWithholding, totals, null, DocumentObservations.empty(),
                someCurrency(), List.of(aLine()));

        assertThat(note.totals().withholdingAmount().value()).isEqualByComparingTo("4.50");
    }

    @Test
    @DisplayName("a negative line quantity is rejected unless the series is rectifying")
    void aNegativeLineQuantityIsRejectedUnlessTheSeriesIsRectifying() {
        assertThatThrownBy(() -> PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of(aNegativeLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be negative because the billing series");
    }

    @Test
    @DisplayName("a rectifying note accepts a negative line quantity")
    void aRectifyingNoteAcceptsANegativeLineQuantity() {
        PurchaseNote note = PurchaseNote.create(anId(), BillingSeries.RECTIFYING, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of(aNegativeLine()));

        assertThat(note.series()).isEqualTo(BillingSeries.RECTIFYING);
    }

    @Test
    @DisplayName("two lines cannot share the same line number")
    void twoLinesCannotShareTheSameLineNumber() {
        assertThatThrownBy(() -> create(List.of(aLine(1, "ART-1", "2.000", "15.00", "10.00"),
                aLine(1, "ART-2", "1.000", "20.00", "10.00"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("duplicated line number");
    }

    @Test
    @DisplayName("the base of the breakdown must match the sum of the line totals")
    void theBaseOfTheBreakdownMustMatchTheSumOfTheLineTotals() {
        DocumentTotals incoherent = DocumentTotals.create(amount("31.00"), amount("6.30"), amount("0.00"),
                amount("37.30"), List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                        VatRate.create(new BigDecimal("21.00")), amount("31.00"), amount("6.30"),
                        amount("37.30"))));

        assertThatThrownBy(() -> PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), incoherent, null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("does not match the sum of the line totals");
    }

    @Test
    @DisplayName("the freight cost explains the difference between the breakdown and the lines")
    void theFreightCostExplainsTheDifferenceBetweenTheBreakdownAndTheLines() {
        ShippingDetails shipping = ShippingDetails.create(TransportType.PAID, null, null, null, amount("10.00"));
        DocumentTotals withFreight = DocumentTotals.create(amount("40.00"), amount("6.30"), amount("0.00"),
                amount("46.30"), List.of(VatBreakdownLine.create(ProductVatType.STANDARD,
                        VatRate.create(new BigDecimal("21.00")), amount("40.00"), amount("6.30"),
                        amount("46.30"))));

        PurchaseNote note = PurchaseNote.create(anId(), BillingSeries.MAIN, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), withFreight, shipping,
                DocumentObservations.empty(), someCurrency(), List.of(aLine()));

        assertThat(note.shippingDetails().freightCost().value()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("two notes with the same identity are the same document")
    void twoNotesWithTheSameIdentityAreTheSameDocument() {
        PurchaseNote one = create(List.of(aLine()));
        PurchaseNote other = create(List.of(aLine()));

        assertThat(one).isEqualTo(other);
        assertThat(one.hashCode()).isEqualTo(other.hashCode());
    }

    @Test
    @DisplayName("the identity of a note is the exercise and the number, never the series")
    void theIdentityOfANoteIsTheExerciseAndTheNumberNeverTheSeries() {
        PurchaseNote one = create(List.of(aLine()));
        PurchaseNote other = PurchaseNote.create(anId(), BillingSeries.RECTIFYING, someDates(), References.empty(),
                aProvider(), null, null, null, aTaxConfiguration(), someTotals(), null,
                DocumentObservations.empty(), someCurrency(), List.of(aLine()));

        assertThat(one).isEqualTo(other);
    }

    @Test
    @DisplayName("the document currency is the currency the note was built with")
    void theDocumentCurrencyIsTheCurrencyTheNoteWasBuiltWith() {
        DocumentCurrency currency = someCurrency();

        assertThat(create(List.of(aLine())).currency().currency()).isEqualTo(currency.currency());
    }
}
