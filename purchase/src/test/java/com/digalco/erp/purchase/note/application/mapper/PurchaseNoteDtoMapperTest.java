package com.digalco.erp.purchase.note.application.mapper;

import com.digalco.erp.purchase.note.application.PurchaseNoteDtoFixtures;
import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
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
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.digalco.erp.purchase.note.application.PurchaseNoteDtoFixtures.aDto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PurchaseNoteDtoMapper (the canonical translation of the purchase note)")
class PurchaseNoteDtoMapperTest {

    private final PurchaseNoteDtoMapper mapper = new PurchaseNoteDtoMapper();

    @Test
    @DisplayName("A null note becomes a null DTO instead of an exception")
    void aNullNoteBecomesANullDto() {
        assertThat(mapper.toDto(null)).isNull();
    }

    @Test
    @DisplayName("The identity and the series of the note travel to the DTO")
    void theIdentityAndTheSeriesOfTheNoteTravelToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.exercise()).isEqualTo(2026);
        assertThat(dto.series()).isEqualTo("MAIN");
        assertThat(dto.number()).isEqualTo(42);
    }

    @Test
    @DisplayName("The dates of the document travel to the DTO")
    void theDatesOfTheDocumentTravelToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.dates().issueDate()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(dto.dates().orderDate()).isEqualTo(LocalDate.of(2026, 2, 25));
        assertThat(dto.dates().deliveryDate())
                .as("the purchase header has no column for the delivery date")
                .isNull();
    }

    @Test
    @DisplayName("Only the reference the ERP stores travels to the DTO")
    void onlyTheReferenceTheErpStoresTravelsToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.references().orderReference()).isEqualTo("PED-1");
        assertThat(dto.references().customerOrderReference())
                .as("the purchase header has no column for the customer order reference")
                .isNull();
        assertThat(dto.references().webOrderReference())
                .as("the purchase header has no column for the web order reference")
                .isNull();
    }

    @Test
    @DisplayName("The code of the provider travels to the DTO and its trade name is absent")
    void theCodeOfTheProviderTravelsToTheDtoAndItsTradeNameIsAbsent() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.provider().code()).isEqualTo(42);
        assertThat(dto.provider().tradeName())
                .as("the purchase header only stores the code of the provider")
                .isNull();
    }

    @Test
    @DisplayName("The name of the payment method travels to the DTO")
    void theNameOfThePaymentMethodTravelsToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.paymentMethod().paymentMethod()).isEqualTo("Contado");
    }

    @Test
    @DisplayName("The periodicity of the billing is absent because the ERP has no column for it")
    void thePeriodicityOfTheBillingIsAbsent() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.billingType()).isNull();
    }

    @Test
    @DisplayName("The tax configuration travels to the DTO with its rates")
    void theTaxConfigurationTravelsToTheDtoWithItsRates() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.taxConfiguration().vatRegime()).isEqualTo("R1");
        assertThat(dto.taxConfiguration().vatExemption()).isEqualTo("NONE");
        assertThat(dto.taxConfiguration().vatRates()).hasSize(1);
        assertThat(dto.taxConfiguration().vatRates().get(0).vatType()).isEqualTo("STANDARD");
        assertThat(dto.taxConfiguration().vatRates().get(0).percentage()).isEqualByComparingTo("21.00");
        assertThat(dto.taxConfiguration().withholding()).isNull();
    }

    @Test
    @DisplayName("The retention travels to the DTO when the document carries one")
    void theRetentionTravelsToTheDtoWhenTheDocumentCarriesOne() {
        PurchaseNote note = aRehydratedNoteWithWithholding();

        PurchaseNoteDto dto = mapper.toDto(note);

        assertThat(dto.taxConfiguration().withholding().rate()).isEqualByComparingTo("15.00");
        assertThat(dto.taxConfiguration().withholding().base()).isEqualByComparingTo("50.00");
        assertThat(dto.taxConfiguration().withholding().amount()).isEqualByComparingTo("7.50");
    }

    @Test
    @DisplayName("The totals and the breakdown of the document travel to the DTO")
    void theTotalsAndTheBreakdownOfTheDocumentTravelToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.totals().taxableBase()).isEqualByComparingTo("50.00");
        assertThat(dto.totals().taxAmount()).isEqualByComparingTo("10.50");
        assertThat(dto.totals().withholdingAmount()).isEqualByComparingTo("0.00");
        assertThat(dto.totals().total()).isEqualByComparingTo("60.50");
        assertThat(dto.totals().breakdown()).hasSize(1);
        assertThat(dto.totals().breakdown().get(0).vatType()).isEqualTo("STANDARD");
        assertThat(dto.totals().breakdown().get(0).percentage()).isEqualByComparingTo("21.00");
        assertThat(dto.totals().breakdown().get(0).taxableBase()).isEqualByComparingTo("50.00");
        assertThat(dto.totals().breakdown().get(0).taxAmount()).isEqualByComparingTo("10.50");
        assertThat(dto.totals().breakdown().get(0).totalAmount()).isEqualByComparingTo("60.50");
    }

    @Test
    @DisplayName("The shipping travels to the DTO with the code of the carrier and without the URL")
    void theShippingTravelsToTheDtoWithTheCodeOfTheCarrierAndWithoutTheUrl() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.shippingDetails().transportType()).isEqualTo("PAID");
        assertThat(dto.shippingDetails().carrier().code()).isEqualTo(7);
        assertThat(dto.shippingDetails().carrier().name())
                .as("the purchase header only stores the code of the carrier")
                .isNull();
        assertThat(dto.shippingDetails().tracking().code()).isEqualTo("TRK-1");
        assertThat(dto.shippingDetails().tracking().url())
                .as("the purchase header has no column for the tracking URL")
                .isNull();
        assertThat(dto.shippingDetails().weight()).isEqualByComparingTo("1.500");
        assertThat(dto.shippingDetails().freightCost()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("The observations travel to the DTO")
    void theObservationsTravelToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.observations().publicObservations()).isEqualTo("Entregado en obra");
        assertThat(dto.observations().internalObservations()).isNull();
    }

    @Test
    @DisplayName("The currency and the exchange rate of the document travel to the DTO")
    void theCurrencyAndTheExchangeRateOfTheDocumentTravelToTheDto() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.currency().currency()).isEqualTo("EUR");
        assertThat(dto.currency().exchangeRate()).isEqualByComparingTo("1");
    }

    @Test
    @DisplayName("The lines of the note travel to the DTO with their commercial and fiscal values")
    void theLinesOfTheNoteTravelToTheDtoWithTheirCommercialAndFiscalValues() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.lines()).hasSize(1);
        PurchaseNoteDto.Line line = dto.lines().get(0);
        assertThat(line.lineNumber()).isEqualTo(1);
        assertThat(line.sku()).isEqualTo("ART-1");
        assertThat(line.description()).isEqualTo("Materia prima");
        assertThat(line.weight()).isEqualByComparingTo("1.500");
        assertThat(line.quantity()).isEqualByComparingTo("2.000");
        assertThat(line.pricing().unitCost()).isEqualByComparingTo("10.00");
        assertThat(line.pricing().unitPrice()).isEqualByComparingTo("15.00");
        assertThat(line.pricing().discount().kind()).isEqualTo("NONE");
        assertThat(line.taxInfo().vatType()).isEqualTo("STANDARD");
        assertThat(line.taxInfo().vatRate()).isEqualByComparingTo("21.00");
        assertThat(line.serialNumbers()).isEmpty();
    }

    @Test
    @DisplayName("The warranty of a line is absent because the ERP has no column for it")
    void theWarrantyOfALineIsAbsent() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.lines().get(0).warrantyDays()).isNull();
    }

    @Test
    @DisplayName("The batches of a line are always empty because the ERP has no column for them")
    void theBatchesOfALineAreAlwaysEmpty() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.lines().get(0).batches()).isEmpty();
    }

    @Test
    @DisplayName("The agent of the document travels to the DTO when the note carries one")
    void theAgentOfTheDocumentTravelsToTheDtoWhenTheNoteCarriesOne() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNoteWithAgent());

        assertThat(dto.commercialAgent()).isEqualTo("Agente Comercial");
    }

    @Test
    @DisplayName("The absent agent of the document travels to the DTO as null")
    void theAbsentAgentOfTheDocumentTravelsToTheDtoAsNull() {
        PurchaseNoteDto dto = mapper.toDto(aRehydratedNote());

        assertThat(dto.commercialAgent()).isNull();
    }

    @Test
    @DisplayName("The validated construction builds the whole aggregate")
    void theValidatedConstructionBuildsTheWholeAggregate() {
        PurchaseNote note = mapper.toDomain(aDto(), PurchaseNoteDtoMapper.Construction.VALIDATED);

        assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(note.id().exercise().value()).isEqualTo(2026);
        assertThat(note.id().number().value()).isEqualTo(42);
        assertThat(note.provider().code().value()).isEqualTo(42);
        assertThat(note.provider().tradeName().value()).isEqualTo("Proveedor Uno");
        assertThat(note.paymentMethod().paymentMethod().value())
                .as("the domain carries the NAME of the payment method, never the catalogue code")
                .isEqualTo("Contado");
        assertThat(note.totals().total().value()).isEqualByComparingTo("36.30");
        assertThat(note.taxConfiguration().vatRegime().code()).isEqualTo("R1");
        assertThat(note.currency().currency().name()).isEqualTo("EUR");
        assertThat(note.lines()).hasSize(1);
        assertThat(note.lines().get(0).sku().value()).isEqualTo("ART-1");
        assertThat(note.lines().get(0).vatType()).isEqualTo(ProductVatType.STANDARD);
    }

    @Test
    @DisplayName("The validated construction rejects a note without lines")
    void theValidatedConstructionRejectsANoteWithoutLines() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                aDto().currency(), List.of());

        assertThatThrownBy(() -> mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must contain at least one line");
    }

    @Test
    @DisplayName("The bypass construction keeps a note whose breakdown does not match its lines")
    void theBypassConstructionKeepsANoteWhoseBreakdownDoesNotMatchItsLines() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(),
                new PurchaseNoteDto.Totals(new BigDecimal("99.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("105.30"),
                        List.of(new PurchaseNoteDto.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("99.00"), new BigDecimal("6.30"), new BigDecimal("105.30")))),
                null, aDto().observations(), aDto().currency(), List.of(PurchaseNoteDtoFixtures.aLine()));

        PurchaseNote note = mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.BYPASS);

        assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("99.00");
        assertThat(note.lines()).hasSize(1);
    }

    @Test
    @DisplayName("An absent order date is rejected in both constructions")
    void anAbsentOrderDateIsRejectedInBothConstructions() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(),
                new PurchaseNoteDto.Dates(aDto().dates().issueDate(), null, null),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                aDto().currency(), List.of(PurchaseNoteDtoFixtures.aLine()));

        for (PurchaseNoteDtoMapper.Construction construction : PurchaseNoteDtoMapper.Construction.values()) {
            assertThatThrownBy(() -> mapper.toDomain(dto, construction))
                    .isInstanceOf(InvalidPurchaseNoteException.class)
                    .hasMessageContaining("dates.orderDate");
        }
    }

    @Test
    @DisplayName("An invalid exercise is rejected in both constructions")
    void anInvalidExerciseIsRejectedInBothConstructions() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                5, aDto().series(), aDto().number(), aDto().dates(), aDto().references(),
                aDto().provider(), null, aDto().paymentMethod(), null, aDto().taxConfiguration(),
                aDto().totals(), null, aDto().observations(), aDto().currency(), List.of(PurchaseNoteDtoFixtures.aLine()));

        for (PurchaseNoteDtoMapper.Construction construction : PurchaseNoteDtoMapper.Construction.values()) {
            assertThatThrownBy(() -> mapper.toDomain(dto, construction))
                    .isInstanceOf(InvalidExerciseException.class);
        }
    }

    @Test
    @DisplayName("An unknown billing series is a malformed payload")
    void anUnknownBillingSeriesIsAMalformedPayload() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), "NOT_A_SERIES", aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                aDto().currency(), List.of(PurchaseNoteDtoFixtures.aLine()));

        assertThatThrownBy(() -> mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }

    @Test
    @DisplayName("An unknown VAT category is a malformed payload")
    void anUnknownVatCategoryIsAMalformedPayload() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                aDto().currency(),
                List.of(new PurchaseNoteDto.Line(1, "ART-1", "Materia prima", new BigDecimal("1.500"),
                        new BigDecimal("2.000"), -1, PurchaseNoteDtoFixtures.aLine().pricing(),
                        new PurchaseNoteDto.TaxInfo("NOT_A_CATEGORY", new BigDecimal("21.00")),
                        List.of(), List.of())));

        assertThatThrownBy(() -> mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }

    @Test
    @DisplayName("An unknown currency is a malformed payload")
    void anUnknownCurrencyIsAMalformedPayload() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null, aDto().paymentMethod(), null,
                aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                new PurchaseNoteDto.Currency("XXX", null), List.of(PurchaseNoteDtoFixtures.aLine()));

        assertThatThrownBy(() -> mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }

    @Test
    @DisplayName("The write path ignores the number of payments of the payment method")
    void theWritePathIgnoresTheNumberOfPaymentsOfThePaymentMethod() {
        PurchaseNoteDto dto = new PurchaseNoteDto(
                aDto().exercise(), aDto().series(), aDto().number(), aDto().dates(),
                aDto().references(), aDto().provider(), null,
                new PurchaseNoteDto.PaymentMethod("Contado", null, null, 3),
                null, aDto().taxConfiguration(), aDto().totals(), null, aDto().observations(),
                aDto().currency(), List.of(PurchaseNoteDtoFixtures.aLine()));

        PurchaseNote note = mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.VALIDATED);

        assertThat(note.paymentMethod().numberOfPayments())
                .as("the purchase column is NUMVEN, whose semantics are still pending the owner")
                .isNull();
    }

    // The note of the fixture is built with the bypass constructor of the aggregate, exactly like
    // the rehydration does: it carries the relaxed sub objects of a stored row.
    private static PurchaseNote aRehydratedNote() {
        return new PurchaseNote(
                PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(42)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(LocalDate.of(2026, 3, 1)), null, Date.of(LocalDate.of(2026, 2, 25))),
                References.create(NoteReference.create("PED-1"), null, null),
                new PurchaseProvider(new Code(42), new TradeName(null)),
                Optional.empty(),
                new PaymentMethod(PaymentMethodName.create("Contado"), null, null, null),
                null,
                new TaxConfiguration(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                        null),
                new DocumentTotals(amount("50.00"), amount("10.50"), amount("0.00"), amount("60.50"),
                        List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                                amount("50.00"), amount("10.50"), amount("60.50")))),
                new ShippingDetails(TransportType.PAID,
                        new Carrier(new Code(7), new ShippingServiceName(null)),
                        Weight.create(new BigDecimal("1.500")),
                        new Tracking("TRK-1", null),
                        amount("10.00")),
                DocumentObservations.create(ObservationText.create("Entregado en obra"), null),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(aLine()));
    }

    private static PurchaseNote aRehydratedNoteWithAgent() {
        return new PurchaseNote(
                PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(42)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(LocalDate.of(2026, 3, 1)), null, Date.of(LocalDate.of(2026, 2, 25))),
                References.create(NoteReference.create("PED-1"), null, null),
                new PurchaseProvider(new Code(42), new TradeName(null)),
                Optional.of(com.digalco.erp.shared.domain.valueobjects.name.AgentName.create("Agente Comercial")),
                new PaymentMethod(PaymentMethodName.create("Contado"), null, null, null),
                null,
                new TaxConfiguration(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                        null),
                new DocumentTotals(amount("50.00"), amount("10.50"), amount("0.00"), amount("60.50"),
                        List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                                amount("50.00"), amount("10.50"), amount("60.50")))),
                null,
                DocumentObservations.create(ObservationText.create("Entregado en obra"), null),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(aLine()));
    }

    private static PurchaseNote aRehydratedNoteWithWithholding() {
        return new PurchaseNote(
                PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(42)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(LocalDate.of(2026, 3, 1)), null, Date.of(LocalDate.of(2026, 2, 25))),
                References.create(NoteReference.create("PED-1"), null, null),
                new PurchaseProvider(new Code(42), new TradeName(null)),
                Optional.empty(),
                new PaymentMethod(PaymentMethodName.create("Contado"), null, null, null),
                null,
                new TaxConfiguration(VatRegime.of("R1"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                        new Withholding(com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate.of(
                                new BigDecimal("15.00")), amount("50.00"), amount("7.50"))),
                new DocumentTotals(amount("50.00"), amount("10.50"), amount("7.50"), amount("53.00"),
                        List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                                amount("50.00"), amount("10.50"), amount("60.50")))),
                null,
                DocumentObservations.create(ObservationText.create("Entregado en obra"), null),
                DocumentCurrency.create(Currency.EUR, null),
                List.of(aLine()));
    }

    private static PurchaseNoteLine aLine() {
        return new PurchaseNoteLine(
                new LineNumber(1),
                ProductSku.create("ART-1"),
                LineDescription.create("Materia prima"),
                Weight.create(new BigDecimal("1.500")),
                Quantity.create(new BigDecimal("2.000")),
                WarrantyDays.create(WarrantyDays.NO_WARRANTY),
                new LineCommercialPricing(amount("10.00"), amount("15.00"), LineDiscount.none(), amount("30.00")),
                new LineTaxInfo(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static Amount amount(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }
}
