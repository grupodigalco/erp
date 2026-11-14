package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.ExchangeRate;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNoteTest {

    private static Exercise exercise() {
        return Exercise.create(2024);
    }

    private static NoteNumber number() {
        return NoteNumber.create(15);
    }

    private static SalesCustomer customer() {
        return SalesCustomer.create(Code.create(7), TradeName.create("Acme"));
    }

    private static TaxConfiguration taxConfiguration() {
        return taxConfiguration(null);
    }

    private static TaxConfiguration taxConfiguration(Withholding withholding) {
        return TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                DocumentVatRates.create(new LinkedHashMap<>()), withholding);
    }

    private static DocumentDates dates(LocalDate orderDate) {
        return DocumentDates.create(null, null, Date.of(orderDate));
    }

    private static References references() {
        return References.create(NoteReference.create("ORD-1"), NoteReference.create("CUST-1"),
                NoteReference.create("WEB-1"));
    }

    private static DocumentObservations observations() {
        return DocumentObservations.create(ObservationText.create("public"),
                ObservationText.create("internal"));
    }

    private static Address address() {
        return Address.create("CALLE", "Main Street", "1", "2", "A", "Madrid", "28001", "Madrid",
                "ES", "Spain");
    }

    private static ShippingDetails shippingDetails(Amount freightCost) {
        return ShippingDetails.create(TransportType.PAID, address(), null, null, null, null, freightCost);
    }

    private static SalesNote create(Exercise exercise,
                                    BillingSeries series,
                                    NoteNumber number,
                                    DocumentDates dates,
                                    References references,
                                    DocumentObservations observations,
                                    SalesCustomer customer,
                                    TaxConfiguration taxConfiguration) {
        return create(exercise, series, number, dates, references, observations, customer, taxConfiguration,
                null, DocumentCurrency.euro());
    }

    private static SalesNote create(Exercise exercise,
                                    BillingSeries series,
                                    NoteNumber number,
                                    DocumentDates dates,
                                    References references,
                                    DocumentObservations observations,
                                    SalesCustomer customer,
                                    TaxConfiguration taxConfiguration,
                                    ShippingDetails shippingDetails,
                                    DocumentCurrency currency) {
        Currency documentCurrency = currency.currency();
        BigDecimal base = new BigDecimal("100.00");
        Amount freightCost = shippingDetails == null ? null : shippingDetails.freightCost();
        if (freightCost != null && freightCost.currency().equals(documentCurrency)) {
            base = base.add(freightCost.value());
        }
        DocumentTotals totals = totalsFor(taxConfiguration, documentCurrency, base);
        return SalesNote.create(SalesNoteId.create(exercise, number), series, dates, references, customer, null, null,
                BillingType.MONTHLY, taxConfiguration, totals, shippingDetails, observations, currency,
                lines(documentCurrency, "100.00"));
    }

    // The lines of a fixture always explain the taxable base of the document, so the aggregate
    // coherence rules hold for every fixture of this test.
    private static List<SalesNoteLine> lines(Currency currency, String total) {
        Quantity quantity = Quantity.create(new BigDecimal("1"));
        SalesNoteLine line = SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(1)),
                ProductSku.create("SKU-001"),
                LineDescription.create("Router WiFi 6"),
                Weight.ZERO,
                null,
                quantity,
                WarrantyCoverage.none(),
                LineCommercialPricing.create(Amount.create(new BigDecimal("0.00"), currency),
                        Amount.create(new BigDecimal(total), currency), LineDiscount.none(), quantity),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(), List.of());
        return List.of(line);
    }

    private static DocumentTotals validTotals() {
        return totalsFor(Currency.EUR, new BigDecimal("0.00"), new BigDecimal("100.00"));
    }

    private static DocumentTotals totalsFor(TaxConfiguration taxConfiguration, Currency currency) {
        return totalsFor(taxConfiguration, currency, new BigDecimal("100.00"));
    }

    private static DocumentTotals totalsFor(TaxConfiguration taxConfiguration, Currency currency,
                                            BigDecimal base) {
        BigDecimal withholding = new BigDecimal("0.00");
        Withholding configured = taxConfiguration == null ? null : taxConfiguration.withholding();
        if (configured != null && configured.amount() != null
                && configured.amount().currency().equals(currency)) {
            withholding = configured.amount().value();
        }
        return totalsFor(currency, withholding, base);
    }

    private static DocumentTotals totalsFor(Currency currency, BigDecimal withholding) {
        return totalsFor(currency, withholding, new BigDecimal("100.00"));
    }

    private static DocumentTotals totalsFor(Currency currency, BigDecimal withholding, BigDecimal base) {
        BigDecimal tax = base.multiply(new BigDecimal("0.21")).setScale(2, java.math.RoundingMode.HALF_UP);
        VatBreakdownLine line = VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")),
                Amount.create(base, currency),
                Amount.create(tax, currency),
                Amount.create(base.add(tax), currency));
        BigDecimal total = base.add(tax).subtract(withholding);
        return DocumentTotals.create(Amount.create(base, currency),
                Amount.create(tax, currency), Amount.create(withholding, currency),
                Amount.create(total, currency), List.of(line));
    }

    private static SalesNote validNote(LocalDate orderDate) {
        return create(exercise(), BillingSeries.MAIN, number(), dates(orderDate), references(), observations(),
                customer(), taxConfiguration());
    }

    @Test
    @DisplayName("create with the mandatory sub value objects exposes them through the accessors")
    void create_with_mandatory_sub_value_objects_exposes_them_through_accessors() {
        SalesNote note = validNote(LocalDate.of(2024, 1, 15));

        assertThat(note.id().exercise()).isEqualTo(exercise());
        assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(note.id().number()).isEqualTo(number());
        assertThat(note.dates()).isEqualTo(dates(LocalDate.of(2024, 1, 15)));
        assertThat(note.references()).isEqualTo(references());
        assertThat(note.observations()).isEqualTo(observations());
        assertThat(note.customer()).isEqualTo(customer());
        assertThat(note.paymentMethod()).isNull();
        assertThat(note.billingType()).isEqualTo(BillingType.MONTHLY);
        assertThat(note.taxConfiguration()).isEqualTo(taxConfiguration());
        assertThat(note.shippingDetails()).isNull();
        assertThat(note.currency()).isEqualTo(DocumentCurrency.euro());
    }

    @Test
    @DisplayName("create with a null exercise is rejected")
    void create_with_null_exercise_is_rejected() {
        assertThatThrownBy(() -> create(null, BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("exercise");
    }

    @Test
    @DisplayName("create with a null series is rejected")
    void create_with_null_series_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), null, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("series");
    }

    @Test
    @DisplayName("create with a null number is rejected")
    void create_with_null_number_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, null, dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("number");
    }

    @Test
    @DisplayName("create with a null dates is rejected")
    void create_with_null_dates_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), null,
                references(), observations(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("dates");
    }

    @Test
    @DisplayName("create with a null references is rejected")
    void create_with_null_references_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                null, observations(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("references");
    }

    @Test
    @DisplayName("create with null observations is rejected")
    void create_with_null_observations_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), null, customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("observations");
    }

    @Test
    @DisplayName("create with a null customer is rejected")
    void create_with_null_customer_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), null, taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("customer");
    }

    @Test
    @DisplayName("create with a null tax configuration is rejected")
    void create_with_null_tax_configuration_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("taxConfiguration");
    }

    @Test
    @DisplayName("create with a null document currency is rejected")
    void create_with_null_document_currency_is_rejected() {
        assertThatThrownBy(() -> SalesNote.create(SalesNoteId.create(exercise(), number()), BillingSeries.MAIN, dates(LocalDate.of(2024, 1, 15)),
                references(), customer(), null, null, BillingType.MONTHLY, taxConfiguration(), validTotals(), null,
                observations(), null, lines(Currency.EUR, "100.00")))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("currency");
    }

    @Test
    @DisplayName("create accepts null optional fields")
    void create_accepts_null_optional_fields() {
        DocumentDates dates = DocumentDates.create(null, null, Date.of(LocalDate.of(2024, 1, 15)));

        SalesNote note = SalesNote.create(SalesNoteId.create(exercise(), number()), BillingSeries.MAIN, dates,
                References.empty(), customer(),
                null, null, null, taxConfiguration(), validTotals(), null, DocumentObservations.empty(),
                DocumentCurrency.euro(), lines(Currency.EUR, "100.00"));

        assertThat(note.dates().issueDate()).isNull();
        assertThat(note.dates().deliveryDate()).isNull();
        assertThat(note.paymentMethod()).isNull();
        assertThat(note.billingType()).isNull();
        assertThat(note.shippingDetails()).isNull();
    }

    @Test
    @DisplayName("create with the euro document currency exposes the euro and the unit exchange rate")
    void create_with_the_euro_document_currency_exposes_the_euro_and_the_unit_exchange_rate() {
        SalesNote note = validNote(LocalDate.of(2024, 1, 15));

        assertThat(note.currency().currency()).isEqualTo(Currency.EUR);
        assertThat(note.currency().exchangeRate()).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create with a foreign document currency exposes the currency and the informed exchange rate")
    void create_with_a_foreign_document_currency_exposes_the_currency_and_the_informed_exchange_rate() {
        SalesNote note = create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration(), null,
                DocumentCurrency.create(Currency.USD, new BigDecimal("1.1")));

        assertThat(note.currency().currency()).isEqualTo(Currency.USD);
        assertThat(note.currency().exchangeRate().rate()).isEqualByComparingTo("1.1");
    }

    @Test
    @DisplayName("create rejects a freight cost in a currency other than the document currency")
    void create_rejects_a_freight_cost_in_a_currency_other_than_the_document_currency() {
        ShippingDetails shippingDetails = shippingDetails(Amount.create(new BigDecimal("12.50"), Currency.USD));

        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(), taxConfiguration(),
                shippingDetails, DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("shippingDetails.freightCost");
    }

    @Test
    @DisplayName("create rejects a withholding base in a currency other than the document currency")
    void create_rejects_a_withholding_base_in_a_currency_other_than_the_document_currency() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")),
                Amount.create(new BigDecimal("100.00"), Currency.USD), null);

        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(),
                taxConfiguration(withholding), null, DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxConfiguration.withholding.base");
    }

    @Test
    @DisplayName("create rejects a withholding amount in a currency other than the document currency")
    void create_rejects_a_withholding_amount_in_a_currency_other_than_the_document_currency() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), null,
                Amount.create(new BigDecimal("15.00"), Currency.USD));

        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(),
                taxConfiguration(withholding), null, DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxConfiguration.withholding.amount");
    }

    @Test
    @DisplayName("create accepts a freight cost and a withholding in the document currency")
    void create_accepts_a_freight_cost_and_a_withholding_in_the_document_currency() {
        ShippingDetails shippingDetails = shippingDetails(Amount.create(new BigDecimal("12.50"), Currency.EUR));
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")),
                Amount.create(new BigDecimal("100.00"), Currency.EUR),
                Amount.create(new BigDecimal("15.00"), Currency.EUR));

        SalesNote note = create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration(withholding), shippingDetails,
                DocumentCurrency.euro());

        assertThat(note.shippingDetails()).isEqualTo(shippingDetails);
        assertThat(note.taxConfiguration().withholding()).isEqualTo(withholding);
    }

    @Test
    @DisplayName("create accepts a note without shipping details and without withholding")
    void create_accepts_a_note_without_shipping_details_and_without_withholding() {
        SalesNote note = validNote(LocalDate.of(2024, 1, 15));

        assertThat(note.shippingDetails()).isNull();
        assertThat(note.taxConfiguration().withholding()).isNull();
    }

    @Test
    @DisplayName("two notes with the same business key are equal and share the hash code")
    void two_notes_with_same_business_key_are_equal() {
        SalesNote first = validNote(LocalDate.of(2024, 1, 15));
        SalesNote second = validNote(LocalDate.of(2024, 2, 20));

        assertThat(first.id()).isEqualTo(second.id());
        assertThat(first.id().exercise()).isEqualTo(exercise());
        assertThat(first.id().number()).isEqualTo(number());
        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
    }

    @Test
    @DisplayName("a note with a different number is not equal")
    void note_with_different_number_is_not_equal() {
        SalesNote first = validNote(LocalDate.of(2024, 1, 15));
        SalesNote second = create(exercise(), BillingSeries.MAIN, NoteNumber.create(16),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(), taxConfiguration());

        assertThat(first.id()).isNotEqualTo(second.id());
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("two notes with the same exercise and number but a different series are equal")
    void two_notes_with_same_exercise_and_number_but_different_series_are_equal() {
        SalesNote first = create(exercise(), BillingSeries.MAIN, number(),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(), taxConfiguration());
        SalesNote second = create(exercise(), BillingSeries.RECTIFYING, number(),
                dates(LocalDate.of(2024, 2, 20)), references(), observations(), customer(), taxConfiguration());

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
        assertThat(first.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(second.series()).isEqualTo(BillingSeries.RECTIFYING);
    }

    @Test
    @DisplayName("a note with a different exercise is not equal")
    void note_with_different_exercise_is_not_equal() {
        SalesNote first = validNote(LocalDate.of(2024, 1, 15));
        SalesNote second = create(Exercise.create(2025), BillingSeries.MAIN, number(),
                dates(LocalDate.of(2024, 1, 15)), references(), observations(), customer(), taxConfiguration());

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("the toString of a bypass built note does not fail on null fields")
    void toString_of_bypass_built_note_does_not_fail_on_null_fields() {
        SalesNote note = new SalesNote(new SalesNoteId(null, null), null, null, null, null, null, null, null, null,
                null, null, null, null, null);

        assertThat(note.toString()).contains("SalesNote{");
    }

    @Test
    @DisplayName("create with a commercial agent exposes it through the accessor")
    void create_with_a_commercial_agent_exposes_it_through_the_accessor() {
        AgentName agent = AgentName.create("DIGALCO");

        SalesNote note = SalesNote.create(SalesNoteId.create(exercise(), number()), BillingSeries.MAIN,
                dates(LocalDate.of(2024, 1, 15)),
                references(), customer(), agent, null, BillingType.MONTHLY, taxConfiguration(), validTotals(), null,
                observations(), DocumentCurrency.euro(), lines(Currency.EUR, "100.00"));

        assertThat(note.commercialAgent()).contains(AgentName.create("DIGALCO"));
    }

    @Test
    @DisplayName("create without a commercial agent exposes an empty commercial agent")
    void create_without_a_commercial_agent_exposes_an_empty_commercial_agent() {
        SalesNote note = create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), observations(), customer(), taxConfiguration());

        assertThat(note.commercialAgent()).isEmpty();
    }

    @Test
    @DisplayName("create with a commercial agent without a value exposes an empty commercial agent")
    void create_with_a_commercial_agent_without_a_value_exposes_an_empty_commercial_agent() {
        AgentName legacyAgent = new AgentName(null);

        SalesNote note = SalesNote.create(SalesNoteId.create(exercise(), number()), BillingSeries.MAIN,
                dates(LocalDate.of(2024, 1, 15)),
                references(), customer(), legacyAgent, null, BillingType.MONTHLY, taxConfiguration(), validTotals(),
                null, observations(), DocumentCurrency.euro(), lines(Currency.EUR, "100.00"));

        assertThat(note.commercialAgent()).isEmpty();
    }

    @Test
    @DisplayName("create with null totals is rejected")
    void create_with_null_totals_is_rejected() {
        assertThatThrownBy(() -> createWithTotals(null, taxConfiguration(), DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("totals");
    }

    @Test
    @DisplayName("create rejects totals in a currency other than the document currency")
    void create_rejects_totals_in_a_currency_other_than_the_document_currency() {
        assertThatThrownBy(() -> createWithTotals(totalsFor(Currency.USD, new BigDecimal("0.00")),
                taxConfiguration(), DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("totals");
    }

    @Test
    @DisplayName("create rejects a withholding amount that does not match the tax configuration")
    void create_rejects_a_withholding_amount_that_does_not_match_the_tax_configuration() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), null,
                Amount.create(new BigDecimal("15.00"), Currency.EUR));

        assertThatThrownBy(() -> createWithTotals(totalsFor(Currency.EUR, new BigDecimal("10.00")),
                taxConfiguration(withholding), DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("totals.withholdingAmount");
    }

    @Test
    @DisplayName("create rejects a withholding amount when the tax configuration applies no withholding")
    void create_rejects_a_withholding_amount_when_the_tax_configuration_applies_no_withholding() {
        assertThatThrownBy(() -> createWithTotals(totalsFor(Currency.EUR, new BigDecimal("15.00")),
                taxConfiguration(), DocumentCurrency.euro()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("totals.withholdingAmount");
    }

    @Test
    @DisplayName("create accepts a withholding amount matching the tax configuration")
    void create_accepts_a_withholding_amount_matching_the_tax_configuration() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), null,
                Amount.create(new BigDecimal("15.00"), Currency.EUR));
        DocumentTotals totals = totalsFor(Currency.EUR, new BigDecimal("15.00"));

        SalesNote note = createWithTotals(totals, taxConfiguration(withholding), DocumentCurrency.euro());

        assertThat(note.totals()).isEqualTo(totals);
    }

    @Test
    @DisplayName("create exposes the document totals through the accessor")
    void create_exposes_the_document_totals_through_the_accessor() {
        SalesNote note = validNote(LocalDate.of(2024, 1, 15));

        assertThat(note.totals()).isEqualTo(validTotals());
    }

    private static SalesNote createWithTotals(DocumentTotals totals, TaxConfiguration taxConfiguration,
                                              DocumentCurrency currency) {
        return SalesNote.create(SalesNoteId.create(exercise(), number()), BillingSeries.MAIN,
                dates(LocalDate.of(2024, 1, 15)),
                references(), customer(), null, null, BillingType.MONTHLY, taxConfiguration, totals, null,
                observations(), currency,
                totals == null ? List.of() : lines(currency.currency(), totals.taxableBase().value().toPlainString()));
    }
}
