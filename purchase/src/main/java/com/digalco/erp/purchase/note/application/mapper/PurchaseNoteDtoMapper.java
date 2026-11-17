package com.digalco.erp.purchase.note.application.mapper;

import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.BatchNumber;
import com.digalco.erp.purchase.note.domain.model.vo.Carrier;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.note.domain.model.vo.LineBatchAllocation;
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
import com.digalco.erp.shared.domain.valueobjects.money.InvalidCurrencyException;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.InvalidVatRegimeException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The canonical translation of the purchase note: the DTO of the contract becomes the aggregate
// and the aggregate becomes the DTO of the answer.
public final class PurchaseNoteDtoMapper {

    // How the aggregate is built. The synchronization rejects a note whose invariants do not
    // hold; the audit reports that same discrepancy instead of rejecting the payload (ADR-007).
    public enum Construction {
        VALIDATED,
        BYPASS
    }

    // The warranty of a line is optional in the contract, and a line without warranty carries the
    // sentinel of the shared value object.
    private static final int NO_WARRANTY = WarrantyDays.NO_WARRANTY;

    public PurchaseNote toDomain(PurchaseNoteDto dto, Construction construction) {
        // The document currency is resolved once and pushed down to every amount, because the
        // aggregate requires that every money of the note shares the currency of the document.
        PurchaseNoteDto.Currency currencyDto = dto.currency();
        if (currencyDto == null) {
            throw new InvalidPurchaseNoteException("currency");
        }
        Currency currency = currency(currencyDto);
        Exercise exercise = Exercise.create(requireInt(dto.exercise(), "exercise"));
        BillingSeries series = enumValue(BillingSeries.class, dto.series(), "series");
        NoteNumber number = NoteNumber.create(requireInt(dto.number(), "number"));
        return switch (construction) {
            case VALIDATED -> PurchaseNote.create(
                    PurchaseNoteId.create(exercise, number),
                    series,
                    dates(dto.dates()),
                    references(dto.references()),
                    provider(dto.provider()),
                    commercialAgent(dto.commercialAgent()),
                    paymentMethod(dto.paymentMethod()),
                    billingType(dto.billingType()),
                    taxConfiguration(dto.taxConfiguration(), currency),
                    totals(dto.totals(), currency),
                    shippingDetails(dto.shippingDetails(), currency),
                    observations(dto.observations()),
                    DocumentCurrency.create(currency, currencyDto.exchangeRate()),
                    lines(dto.lines(), currency, construction));
            case BYPASS -> new PurchaseNote(
                    PurchaseNoteId.create(exercise, number),
                    series,
                    dates(dto.dates()),
                    references(dto.references()),
                    provider(dto.provider()),
                    Optional.ofNullable(commercialAgent(dto.commercialAgent())),
                    paymentMethod(dto.paymentMethod()),
                    billingType(dto.billingType()),
                    taxConfiguration(dto.taxConfiguration(), currency),
                    totals(dto.totals(), currency),
                    shippingDetails(dto.shippingDetails(), currency),
                    observations(dto.observations()),
                    DocumentCurrency.create(currency, currencyDto.exchangeRate()),
                    lines(dto.lines(), currency, construction));
        };
    }

    // The inverse direction: the aggregate becomes the DTO of the contract. The snapshot is
    // deliberately relaxed (ADR-007), so every value is read through its accessor and an absent
    // value becomes a null instead of an exception.
    public PurchaseNoteDto toDto(PurchaseNote note) {
        if (note == null) {
            return null;
        }
        PurchaseNoteId id = note.id();
        return new PurchaseNoteDto(
                exercise(id == null ? null : id.exercise()),
                series(note.series()),
                number(id == null ? null : id.number()),
                dates(note.dates()),
                references(note.references()),
                provider(note.provider()),
                commercialAgent(note.commercialAgent()),
                paymentMethod(note.paymentMethod()),
                billingType(note.billingType()),
                taxConfiguration(note.taxConfiguration()),
                totals(note.totals()),
                shippingDetails(note.shippingDetails()),
                observations(note.observations()),
                currency(note.currency()),
                lines(note.lines()));
    }

    // A currency the domain cannot resolve is a defect of the payload, so it is reported with the
    // malformed payload shape of the purchase module and never as a raw domain failure.
    private static Currency currency(PurchaseNoteDto.Currency dto) {
        try {
            return Currency.fromCode(dto.currency());
        } catch (InvalidCurrencyException e) {
            throw new InvalidPurchaseNoteValueException("currency.currency", dto.currency(), "unknown value");
        }
    }

    private static DocumentDates dates(PurchaseNoteDto.Dates dto) {
        if (dto == null) {
            return DocumentDates.create(null, null, null);
        }
        return DocumentDates.create(Date.of(dto.issueDate()), Date.of(dto.deliveryDate()),
                Date.of(dto.orderDate()));
    }

    private static References references(PurchaseNoteDto.References dto) {
        if (dto == null) {
            return References.create(null, null, null);
        }
        return References.create(noteReference(dto.orderReference()),
                noteReference(dto.customerOrderReference()), noteReference(dto.webOrderReference()));
    }

    // An absent reference is not an error: the contract marks the three reference fields optional.
    private static NoteReference noteReference(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return NoteReference.create(raw);
    }

    private static PurchaseProvider provider(PurchaseNoteDto.Provider dto) {
        if (dto == null) {
            return PurchaseProvider.create(null, null);
        }
        return PurchaseProvider.create(Code.create(requireInt(dto.code(), "provider.code")),
                TradeName.create(dto.tradeName()));
    }

    // A blank agent means "no agent assigned", so it maps to an absent agent instead of a name.
    private static AgentName commercialAgent(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return AgentName.create(raw);
    }

    private static PaymentMethod paymentMethod(PurchaseNoteDto.PaymentMethod dto) {
        if (dto == null) {
            return null;
        }
        return PaymentMethod.create(
                PaymentMethodName.create(dto.paymentMethod()),
                PaymentDays.of(dto.paymentDays()),
                dto.intervalDays() == null ? null : PaymentIntervalDays.create(dto.intervalDays()),
                // The number of payments is never written: the purchase column is NUMVEN, whose
                // semantics are still pending the confirmation of the owner (ADR-063). The field is
                // published because the read path rehydrates it, and it is ignored by the write path.
                null);
    }

    private static BillingType billingType(String raw) {
        return raw == null ? null : enumValue(BillingType.class, raw, "billingType");
    }

    private static TaxConfiguration taxConfiguration(PurchaseNoteDto.TaxConfiguration dto, Currency currency) {
        if (dto == null) {
            return TaxConfiguration.create(null, null, null, null);
        }
        return TaxConfiguration.create(
                vatRegime(dto.vatRegime()),
                enumValue(VatExemption.class, dto.vatExemption(), "taxConfiguration.vatExemption"),
                DocumentVatRates.create(vatRates(dto.vatRates())),
                withholding(dto.withholding(), currency));
    }

    // A regime the shared value object rejects is a defect of the payload, not of the business.
    private static VatRegime vatRegime(String raw) {
        try {
            return VatRegime.of(raw);
        } catch (InvalidVatRegimeException e) {
            throw new InvalidPurchaseNoteValueException("taxConfiguration.vatRegime", raw, "unknown value");
        }
    }

    private static Map<ProductVatType, VatRate> vatRates(List<PurchaseNoteDto.VatRate> dtos) {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        if (dtos == null) {
            return rates;
        }
        for (PurchaseNoteDto.VatRate dto : dtos) {
            rates.put(vatType(dto.vatType(), "taxConfiguration.vatRates"), VatRate.create(dto.percentage()));
        }
        return rates;
    }

    private static Withholding withholding(PurchaseNoteDto.Withholding dto, Currency currency) {
        if (dto == null) {
            return null;
        }
        return Withholding.create(
                WithholdingRate.of(dto.rate()),
                dto.base() == null ? null : Amount.create(dto.base(), currency),
                dto.amount() == null ? null : Amount.create(dto.amount(), currency));
    }

    private static DocumentTotals totals(PurchaseNoteDto.Totals dto, Currency currency) {
        if (dto == null) {
            return DocumentTotals.create(null, null, null, null, List.of());
        }
        return DocumentTotals.create(
                Amount.create(dto.taxableBase(), currency),
                Amount.create(dto.taxAmount(), currency),
                Amount.create(dto.withholdingAmount(), currency),
                Amount.create(dto.total(), currency),
                breakdown(dto.breakdown(), currency));
    }

    private static List<VatBreakdownLine> breakdown(List<PurchaseNoteDto.BreakdownLine> dtos,
                                                     Currency currency) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream()
                .map(dto -> VatBreakdownLine.create(
                        vatType(dto.vatType(), "totals.breakdown"),
                        VatRate.create(dto.percentage()),
                        Amount.create(dto.taxableBase(), currency),
                        Amount.create(dto.taxAmount(), currency),
                        Amount.create(dto.totalAmount(), currency)))
                .toList();
    }

    private static ShippingDetails shippingDetails(PurchaseNoteDto.ShippingDetails dto, Currency currency) {
        if (dto == null) {
            return null;
        }
        return ShippingDetails.create(
                enumValue(TransportType.class, dto.transportType(), "shippingDetails.transportType"),
                carrier(dto.carrier()),
                dto.weight() == null ? null : Weight.create(dto.weight()),
                tracking(dto.tracking()),
                dto.freightCost() == null ? null : Amount.create(dto.freightCost(), currency));
    }

    private static Carrier carrier(PurchaseNoteDto.Carrier dto) {
        if (dto == null) {
            return null;
        }
        return Carrier.create(Code.create(requireInt(dto.code(), "shippingDetails.carrier.code")),
                ShippingServiceName.create(dto.name()));
    }

    private static Tracking tracking(PurchaseNoteDto.Tracking dto) {
        if (dto == null) {
            return null;
        }
        return Tracking.create(dto.code(), dto.url());
    }

    private static DocumentObservations observations(PurchaseNoteDto.Observations dto) {
        if (dto == null) {
            return DocumentObservations.create(null, null);
        }
        return DocumentObservations.create(observationText(dto.publicObservations()),
                observationText(dto.internalObservations()));
    }

    // An absent observation is not an error: the contract marks both observation texts optional.
    private static ObservationText observationText(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ObservationText.create(raw);
    }

    private static List<PurchaseNoteLine> lines(List<PurchaseNoteDto.Line> dtos, Currency currency,
                                                 Construction construction) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream().map(dto -> line(dto, currency, construction)).toList();
    }

    private static PurchaseNoteLine line(PurchaseNoteDto.Line dto, Currency currency,
                                         Construction construction) {
        Quantity quantity = Quantity.create(dto.quantity());
        LineNumber lineNumber = LineNumber.create(requireInt(dto.lineNumber(), "lines.lineNumber"));
        ProductSku sku = ProductSku.create(dto.sku());
        LineDescription description = LineDescription.create(dto.description());
        Weight weight = Weight.create(dto.weight());
        WarrantyDays warranty = WarrantyDays.create(dto.warrantyDays() == null ? NO_WARRANTY : dto.warrantyDays());
        LineCommercialPricing pricing = pricing(dto.pricing(), quantity, currency);
        LineTaxInfo taxInfo = taxInfo(dto.taxInfo());
        List<SerialNumber> serialNumbers = serialNumbers(dto.serialNumbers());
        List<LineBatchAllocation> batches = batches(dto.batches());
        if (construction == Construction.BYPASS) {
            return new PurchaseNoteLine(lineNumber, sku, description, weight, quantity, warranty, pricing, taxInfo,
                    serialNumbers, batches);
        }
        return PurchaseNoteLine.create(lineNumber, sku, description, weight, quantity, warranty, pricing, taxInfo,
                serialNumbers, batches);
    }

    private static LineCommercialPricing pricing(PurchaseNoteDto.Pricing dto, Quantity quantity,
                                                 Currency currency) {
        if (dto == null) {
            return LineCommercialPricing.create(null, null, null, null);
        }
        return LineCommercialPricing.create(
                Amount.create(dto.unitCost(), currency),
                Amount.create(dto.unitPrice(), currency),
                discount(dto.discount(), currency),
                quantity);
    }

    private static LineDiscount discount(PurchaseNoteDto.Discount dto, Currency currency) {
        if (dto == null) {
            return LineDiscount.none();
        }
        return switch (enumValue(LineDiscount.LineDiscountKind.class, dto.kind(), "pricing.discount.kind")) {
            case NONE -> LineDiscount.none();
            case PERCENTAGE_CASCADE -> LineDiscount.percentageCascade(dto.percentageSteps());
            case FIXED_AMOUNT -> LineDiscount.fixedAmount(Amount.create(dto.fixedAmount(), currency));
        };
    }

    private static LineTaxInfo taxInfo(PurchaseNoteDto.TaxInfo dto) {
        if (dto == null) {
            // The tax block of a line is mandatory in the contract, in the domain and in the VO, so
            // a line without it is a payload defect: it would be written with an empty category and
            // it would hide a missing fiscal classification.
            throw new InvalidPurchaseNoteException("lines.taxInfo");
        }
        return LineTaxInfo.create(vatType(dto.vatType(), "lines.taxInfo"), VatRate.create(dto.vatRate()));
    }

    private static List<SerialNumber> serialNumbers(List<String> dtos) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream().map(SerialNumber::create).toList();
    }

    private static List<LineBatchAllocation> batches(List<PurchaseNoteDto.BatchAllocation> dtos) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream()
                .map(dto -> LineBatchAllocation.create(BatchNumber.create(dto.batchNumber()),
                        Quantity.create(dto.quantity())))
                .toList();
    }

    // The VAT category of the wire contract is the English semantic token of the shared enum
    // (ADR-041), and an unknown token is a malformed payload.
    private static ProductVatType vatType(String raw, String fieldName) {
        return ProductVatType.findByValue(raw)
                .orElseThrow(() -> new InvalidPurchaseNoteValueException(fieldName, raw, "unknown value"));
    }

    // A boxed scalar that arrives null is a payload defect, so it is reported as a domain error
    // instead of a NullPointerException.
    private static int requireInt(Integer value, String fieldName) {
        if (value == null) {
            throw new InvalidPurchaseNoteException(fieldName);
        }
        return value;
    }

    // The wire token of an enum is the name of its constant (ADR-041), and Datom may send it in
    // any case, so the token is normalized before it is resolved. The tolerance lives here, at the
    // REST boundary, and not in the domain enums: they know nothing about the wire format.
    private static <E extends Enum<E>> E enumValue(Class<E> type, String raw, String fieldName) {
        if (raw == null) {
            throw new InvalidPurchaseNoteException(fieldName);
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidPurchaseNoteValueException(fieldName, raw, "unknown value");
        }
    }

    private static Integer exercise(Exercise exercise) {
        return exercise == null ? null : exercise.value();
    }

    private static String series(BillingSeries series) {
        return series == null ? null : series.name();
    }

    private static Integer number(NoteNumber number) {
        return number == null ? null : number.value();
    }

    private static PurchaseNoteDto.Dates dates(DocumentDates dates) {
        if (dates == null) {
            return null;
        }
        return new PurchaseNoteDto.Dates(date(dates.issueDate()), date(dates.deliveryDate()),
                date(dates.orderDate()));
    }

    private static LocalDate date(Date date) {
        return date == null ? null : date.value();
    }

    private static PurchaseNoteDto.References references(References references) {
        if (references == null) {
            return null;
        }
        return new PurchaseNoteDto.References(reference(references.orderReference()),
                reference(references.customerOrderReference()), reference(references.webOrderReference()));
    }

    private static String reference(NoteReference reference) {
        return reference == null ? null : reference.value();
    }

    private static PurchaseNoteDto.Provider provider(PurchaseProvider provider) {
        if (provider == null) {
            return null;
        }
        // The trade name is absent on the read path: the header of the purchase note only stores
        // the code of the provider, and the name lives in the master of the provider module.
        return new PurchaseNoteDto.Provider(
                provider.code() == null ? null : provider.code().value(),
                provider.tradeName() == null ? null : provider.tradeName().value());
    }

    private static String commercialAgent(Optional<AgentName> commercialAgent) {
        if (commercialAgent == null) {
            return null;
        }
        return commercialAgent.map(AgentName::value).orElse(null);
    }

    private static PurchaseNoteDto.PaymentMethod paymentMethod(PaymentMethod paymentMethod) {
        if (paymentMethod == null) {
            return null;
        }
        // The name of the payment method is the description of the catalogue row, never the
        // technical code of the FORPAG column (ADR-028).
        return new PurchaseNoteDto.PaymentMethod(
                paymentMethod.paymentMethod() == null ? null : paymentMethod.paymentMethod().value(),
                paymentDays(paymentMethod.paymentDays()),
                paymentMethod.intervalDays() == null ? null : paymentMethod.intervalDays().value(),
                paymentMethod.numberOfPayments() == null ? null : paymentMethod.numberOfPayments().value());
    }

    private static List<Integer> paymentDays(PaymentDays paymentDays) {
        if (paymentDays == null) {
            return null;
        }
        return paymentDays.days().stream().map(day -> day.value()).toList();
    }

    private static String billingType(BillingType billingType) {
        return billingType == null ? null : billingType.name();
    }

    private static PurchaseNoteDto.TaxConfiguration taxConfiguration(TaxConfiguration taxConfiguration) {
        if (taxConfiguration == null) {
            return null;
        }
        return new PurchaseNoteDto.TaxConfiguration(
                taxConfiguration.vatRegime() == null ? null : taxConfiguration.vatRegime().code(),
                taxConfiguration.vatExemption() == null ? null : taxConfiguration.vatExemption().name(),
                vatRates(taxConfiguration.documentVatRates()),
                withholding(taxConfiguration.withholding()));
    }

    // Only the types with a rate of its own travel: the ERP stores the rate of every category of
    // the document, and the categories without rate are absent on the read path.
    private static List<PurchaseNoteDto.VatRate> vatRates(DocumentVatRates documentVatRates) {
        if (documentVatRates == null) {
            return null;
        }
        Map<ProductVatType, VatRate> rates = documentVatRates.rates();
        if (rates == null) {
            return List.of();
        }
        List<PurchaseNoteDto.VatRate> dtos = new ArrayList<>(rates.size());
        for (Map.Entry<ProductVatType, VatRate> entry : rates.entrySet()) {
            dtos.add(new PurchaseNoteDto.VatRate(entry.getKey() == null ? null : entry.getKey().name(),
                    entry.getValue() == null ? null : entry.getValue().value()));
        }
        return dtos;
    }

    private static PurchaseNoteDto.Withholding withholding(Withholding withholding) {
        if (withholding == null) {
            return null;
        }
        return new PurchaseNoteDto.Withholding(
                withholding.rate() == null ? null : withholding.rate().value(),
                amount(withholding.base()),
                amount(withholding.amount()));
    }

    private static PurchaseNoteDto.Totals totals(DocumentTotals totals) {
        if (totals == null) {
            return null;
        }
        return new PurchaseNoteDto.Totals(
                amount(totals.taxableBase()),
                amount(totals.taxAmount()),
                amount(totals.withholdingAmount()),
                amount(totals.total()),
                breakdown(totals.breakdown()));
    }

    private static List<PurchaseNoteDto.BreakdownLine> breakdown(List<VatBreakdownLine> lines) {
        if (lines == null) {
            return null;
        }
        List<PurchaseNoteDto.BreakdownLine> dtos = new ArrayList<>(lines.size());
        for (VatBreakdownLine line : lines) {
            if (line == null) {
                continue;
            }
            dtos.add(new PurchaseNoteDto.BreakdownLine(
                    line.vatType() == null ? null : line.vatType().name(),
                    line.percentage() == null ? null : line.percentage().value(),
                    amount(line.taxableBase()),
                    amount(line.taxAmount()),
                    amount(line.totalAmount())));
        }
        return dtos;
    }

    private static PurchaseNoteDto.ShippingDetails shippingDetails(ShippingDetails shippingDetails) {
        if (shippingDetails == null) {
            return null;
        }
        return new PurchaseNoteDto.ShippingDetails(
                shippingDetails.transportType() == null ? null : shippingDetails.transportType().name(),
                carrier(shippingDetails.carrier()),
                shippingDetails.weight() == null ? null : shippingDetails.weight().kilograms(),
                tracking(shippingDetails.tracking()),
                amount(shippingDetails.freightCost()));
    }

    private static PurchaseNoteDto.Carrier carrier(Carrier carrier) {
        if (carrier == null) {
            return null;
        }
        return new PurchaseNoteDto.Carrier(
                carrier.code() == null ? null : carrier.code().value(),
                carrier.name() == null ? null : carrier.name().value());
    }

    private static PurchaseNoteDto.Tracking tracking(Tracking tracking) {
        if (tracking == null) {
            return null;
        }
        return new PurchaseNoteDto.Tracking(tracking.code(), tracking.url());
    }

    private static PurchaseNoteDto.Observations observations(DocumentObservations observations) {
        if (observations == null) {
            return null;
        }
        return new PurchaseNoteDto.Observations(
                observations.publicObservations() == null ? null : observations.publicObservations().value(),
                observations.internalObservations() == null ? null : observations.internalObservations().value());
    }

    private static PurchaseNoteDto.Currency currency(DocumentCurrency currency) {
        if (currency == null) {
            return null;
        }
        return new PurchaseNoteDto.Currency(
                currency.currency() == null ? null : currency.currency().name(),
                currency.exchangeRate() == null ? null : currency.exchangeRate().rate());
    }

    private static List<PurchaseNoteDto.Line> lines(List<PurchaseNoteLine> lines) {
        if (lines == null) {
            return List.of();
        }
        return lines.stream().map(PurchaseNoteDtoMapper::line).toList();
    }

    private static PurchaseNoteDto.Line line(PurchaseNoteLine line) {
        if (line == null) {
            return null;
        }
        return new PurchaseNoteDto.Line(
                line.lineNumber() == null ? null : line.lineNumber().value(),
                line.sku() == null ? null : line.sku().value(),
                line.description() == null ? null : line.description().value(),
                line.weight() == null ? null : line.weight().kilograms(),
                line.quantity() == null ? null : line.quantity().value(),
                // The line table of the purchase note has no warranty column, so the warranty of
                // the line is absent on the read path.
                null,
                pricing(line.pricing()),
                taxInfo(line.taxInfo()),
                serialNumberValues(line.serialNumbers()),
                batchAllocations(line.batches()));
    }

    private static PurchaseNoteDto.Pricing pricing(LineCommercialPricing pricing) {
        if (pricing == null) {
            return null;
        }
        return new PurchaseNoteDto.Pricing(
                amount(pricing.unitCost()),
                amount(pricing.unitPrice()),
                discount(pricing.discount()));
    }

    private static PurchaseNoteDto.Discount discount(LineDiscount discount) {
        if (discount == null) {
            return null;
        }
        return new PurchaseNoteDto.Discount(
                discount.kind() == null ? null : discount.kind().name(),
                discount.percentageSteps(),
                amount(discount.fixedAmount()));
    }

    private static PurchaseNoteDto.TaxInfo taxInfo(LineTaxInfo taxInfo) {
        if (taxInfo == null) {
            return null;
        }
        return new PurchaseNoteDto.TaxInfo(
                taxInfo.vatType() == null ? null : taxInfo.vatType().name(),
                taxInfo.vatRate() == null ? null : taxInfo.vatRate().value());
    }

    private static List<String> serialNumberValues(List<SerialNumber> serialNumbers) {
        if (serialNumbers == null) {
            return List.of();
        }
        return serialNumbers.stream()
                .map(serialNumber -> serialNumber == null ? null : serialNumber.value())
                .toList();
    }

    // The line table of the purchase note has no batch column, so the batches are always empty:
    // the same limitation the sales note has.
    private static List<PurchaseNoteDto.BatchAllocation> batchAllocations(List<LineBatchAllocation> batches) {
        if (batches == null) {
            return List.of();
        }
        List<PurchaseNoteDto.BatchAllocation> dtos = new ArrayList<>(batches.size());
        for (LineBatchAllocation batch : batches) {
            if (batch == null) {
                continue;
            }
            dtos.add(new PurchaseNoteDto.BatchAllocation(
                    batch.batchNumber() == null ? null : batch.batchNumber().value(),
                    batch.quantity() == null ? null : batch.quantity().value()));
        }
        return dtos;
    }

    private static BigDecimal amount(Amount amount) {
        return amount == null ? null : amount.value();
    }
}
