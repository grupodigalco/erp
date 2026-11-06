package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityForeignCurrency;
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
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteForeignCurrencyMapper (the owner of the foreign currency group)")
class SalesNoteForeignCurrencyMapperTest {

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);

    private static final LocalDate DELIVERY_DATE = LocalDate.of(2026, 3, 12);

    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 3, 1);

    private static final int EXERCISE = 2026;

    private static final int NOTE_NUMBER = 100;

    private static final int CUSTOMER_CODE = 42;

    private static final int CARRIER_CODE = 7;

    @Test
    @DisplayName("a EUR note writes zero, never null, in every *div column")
    void to_entity_writes_zero_in_every_div_column_for_a_euro_note() {
        SalesNoteEntity entity = new SalesNoteEntity();

        SalesNoteForeignCurrencyMapper.toEntity(entity, aEuroNote());

        assertThat(everyDivAmount(entity.getForeignCurrency()))
                .as("the DDL forbids null in these columns, so a EUR note persists zero")
                .hasSize(22)
                .allSatisfy(value -> assertThat(value).isNotNull().isEqualByComparingTo("0.000000"));
    }

    @Test
    @DisplayName("a USD note writes the document amounts in the *div columns")
    void to_entity_writes_the_document_amounts_in_the_div_columns_for_a_usd_note() {
        SalesNoteEntity entity = new SalesNoteEntity();

        SalesNoteForeignCurrencyMapper.toEntity(entity, aUsdNote());

        SalesNoteEntityForeignCurrency group = entity.getForeignCurrency();
        assertThat(group.getTotdiv()).isEqualByComparingTo("233.750000");
        assertThat(group.getImpbas1div()).isEqualByComparingTo("125.000000");
        assertThat(group.getImpbas2div()).isEqualByComparingTo("75.000000");
        assertThat(group.getImpiva1div()).isEqualByComparingTo("26.250000");
        assertThat(group.getImpiva2div()).isEqualByComparingTo("7.500000");
    }

    @Test
    @DisplayName("the update of a EUR note over a foreign currency row writes zero in every *div column")
    void update_writes_zero_in_every_div_column_for_a_euro_note() {
        SalesNoteEntity entity = new SalesNoteEntity();
        SalesNoteForeignCurrencyMapper.toEntity(entity, aUsdNote());

        SalesNoteForeignCurrencyMapper.updateEntity(entity, aEuroNote());

        assertThat(everyDivAmount(entity.getForeignCurrency()))
                .as("an update without foreign currency clears the group to zero")
                .hasSize(22)
                .allSatisfy(value -> assertThat(value).isNotNull().isEqualByComparingTo("0.000000"));
    }

    @Test
    @DisplayName("the update over an absent group recreates it with zeros instead of failing")
    void update_recreates_the_absent_group_with_zeros_for_a_euro_note() {
        SalesNoteEntity entity = new SalesNoteEntity();
        entity.setForeignCurrency(null);

        SalesNoteForeignCurrencyMapper.updateEntity(entity, aEuroNote());

        assertThat(entity.getForeignCurrency()).isNotNull();
        assertThat(everyDivAmount(entity.getForeignCurrency()))
                .hasSize(22)
                .allSatisfy(value -> assertThat(value).isNotNull().isEqualByComparingTo("0.000000"));
    }

    @Test
    @DisplayName("the update of a USD note over an absent group recreates it and writes the amounts")
    void update_recreates_the_absent_group_and_writes_the_amounts_for_a_usd_note() {
        SalesNoteEntity entity = new SalesNoteEntity();
        entity.setForeignCurrency(null);

        SalesNoteForeignCurrencyMapper.updateEntity(entity, aUsdNote());

        assertThat(entity.getForeignCurrency()).isNotNull();
        assertThat(entity.getForeignCurrency().getTotdiv()).isEqualByComparingTo("233.750000");
        assertThat(entity.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("125.000000");
    }

    @Test
    @DisplayName("the read rule takes the base amount for a EUR document")
    void to_domain_amount_takes_the_base_amount_for_a_euro_document() {
        BigDecimal amount = SalesNoteForeignCurrencyMapper.toDomainAmount(Currency.EUR,
                new BigDecimal("231.000000"), new BigDecimal("0.000000"));

        assertThat(amount).isEqualByComparingTo("231.000000");
    }

    @Test
    @DisplayName("the read rule takes the foreign amount for a USD document")
    void to_domain_amount_takes_the_foreign_amount_for_a_usd_document() {
        BigDecimal amount = SalesNoteForeignCurrencyMapper.toDomainAmount(Currency.USD,
                new BigDecimal("187.000000"), new BigDecimal("233.750000"));

        assertThat(amount).isEqualByComparingTo("233.750000");
    }

    @Test
    @DisplayName("the read rule preserves an absent amount")
    void to_domain_amount_preserves_an_absent_amount() {
        assertThat(SalesNoteForeignCurrencyMapper.toDomainAmount(Currency.EUR, null, null)).isNull();
        assertThat(SalesNoteForeignCurrencyMapper.toDomainAmount(Currency.USD, null, null)).isNull();
    }

    private static List<BigDecimal> everyDivAmount(SalesNoteEntityForeignCurrency group) {
        return Arrays.asList(
                group.getTotdiv(),
                group.getDesprodiv(),
                group.getGasfindiv(),
                group.getImppordiv(),
                group.getPunverdiv(),
                group.getImpirpfdiv(),
                group.getIbirpfdiv(),
                group.getImpbas1div(),
                group.getImpbas2div(),
                group.getImpbas3div(),
                group.getImpbas4div(),
                group.getImpbas5div(),
                group.getImpiva1div(),
                group.getImpiva2div(),
                group.getImpiva3div(),
                group.getImpiva4div(),
                group.getImpiva5div(),
                group.getImprec1div(),
                group.getImprec2div(),
                group.getImprec3div(),
                group.getImprec4div(),
                group.getImprec5div());
    }

    // ====================================================================
    // Fixtures
    // ====================================================================

    private static SalesNote aEuroNote() {
        Currency currency = Currency.EUR;
        return buildNote(currency, BigDecimal.ONE,
                List.of(
                        aLine(1, "100.00", "60.00", "1", ProductVatType.STANDARD, "21.00", currency),
                        aLine(2, "50.00", "30.00", "2", ProductVatType.REDUCED, "10.00", currency)),
                new BigDecimal("200.00"), new BigDecimal("31.00"), new BigDecimal("231.00"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "100.00", "21.00", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "100.00", "10.00", currency)));
    }

    private static SalesNote aUsdNote() {
        Currency currency = Currency.USD;
        return buildNote(currency, new BigDecimal("1.25"),
                List.of(
                        aLine(1, "125.00", "75.00", "1", ProductVatType.STANDARD, "21.00", currency),
                        aLine(2, "37.50", "25.00", "2", ProductVatType.REDUCED, "10.00", currency)),
                new BigDecimal("200.00"), new BigDecimal("33.75"), new BigDecimal("233.75"),
                List.of(
                        aBreakdownLine(ProductVatType.STANDARD, "21.00", "125.00", "26.25", currency),
                        aBreakdownLine(ProductVatType.REDUCED, "10.00", "75.00", "7.50", currency)));
    }

    private static SalesNote buildNote(Currency currency,
                                       BigDecimal exchangeRate,
                                       List<SalesNoteLine> lines,
                                       BigDecimal taxableBase,
                                       BigDecimal taxAmount,
                                       BigDecimal total,
                                       List<VatBreakdownLine> breakdown) {
        DocumentTotals totals = DocumentTotals.create(amount(taxableBase, currency), amount(taxAmount, currency),
                amount("0.00", currency), amount(total, currency), breakdown);
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                aVatRates(), null);
        return SalesNote.create(
                Exercise.create(EXERCISE),
                BillingSeries.MAIN,
                NoteNumber.create(NOTE_NUMBER),
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(DELIVERY_DATE), Date.of(ORDER_DATE)),
                References.create(NoteReference.create("ORDER-1"), NoteReference.create("12345"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create("ACME")),
                null,
                PaymentMethod.create(PaymentMethodName.create("Transfer"),
                        PaymentDays.of(List.of(10, 20)), PaymentIntervalDays.create(30), NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                taxConfiguration,
                totals,
                aShipping(),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.create(currency, exchangeRate),
                lines);
    }

    private static DocumentVatRates aVatRates() {
        return DocumentVatRates.create(Map.of(
                ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00"))));
    }

    private static ShippingDetails aShipping() {
        return ShippingDetails.create(
                TransportType.PAID,
                Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña", "ES", "España"),
                Carrier.create(Code.create(CARRIER_CODE), ShippingServiceName.create("SEUR")),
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

    private static Amount amount(BigDecimal value, Currency currency) {
        return Amount.create(value, currency);
    }
}
