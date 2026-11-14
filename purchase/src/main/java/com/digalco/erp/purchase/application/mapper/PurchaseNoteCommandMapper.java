package com.digalco.erp.purchase.application.mapper;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.BatchNumber;
import com.digalco.erp.purchase.domain.model.vo.Carrier;
import com.digalco.erp.purchase.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.domain.model.vo.DocumentObservations;
import com.digalco.erp.purchase.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.domain.model.vo.LineBatchAllocation;
import com.digalco.erp.purchase.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.domain.model.vo.LineDiscount;
import com.digalco.erp.purchase.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.domain.model.vo.NoteReference;
import com.digalco.erp.purchase.domain.model.vo.ObservationText;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseProvider;
import com.digalco.erp.purchase.domain.model.vo.References;
import com.digalco.erp.purchase.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.domain.model.vo.Tracking;
import com.digalco.erp.purchase.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.domain.model.vo.VatExemption;
import com.digalco.erp.purchase.domain.model.vo.VatRate;
import com.digalco.erp.purchase.domain.model.vo.Weight;
import com.digalco.erp.purchase.domain.model.vo.Withholding;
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
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Map;

// The translation of the purchase note commands into the aggregate. It is a static utility
// because it is shared by the synchronization and the audit use cases, and a bean would couple
// the two of them to the same conditional wiring.
public final class PurchaseNoteCommandMapper {

    // How the aggregate is built. The synchronization rejects a note whose invariants do not
    // hold; the audit reports that same discrepancy instead of rejecting the payload (ADR-007).
    public enum Construction {
        VALIDATED,
        BYPASS
    }

    // The warranty of a line is optional in the contract, and a line without warranty carries the
    // sentinel of the shared value object.
    private static final int NO_WARRANTY = WarrantyDays.NO_WARRANTY;

    private PurchaseNoteCommandMapper() {
    }

    public static PurchaseNote toDomain(PurchaseNoteCommand command, Construction construction) {
        // The document currency is resolved once and pushed down to every amount, because the
        // aggregate requires that every money of the note shares the currency of the document.
        PurchaseNoteCommand.Currency currencyDto = command.currency();
        if (currencyDto == null) {
            throw new InvalidPurchaseNoteException("currency");
        }
        Currency currency = currency(currencyDto);
        Exercise exercise = Exercise.create(command.exercise());
        BillingSeries series = enumValue(BillingSeries.class, command.series(), "series");
        NoteNumber number = NoteNumber.create(command.number());
        return switch (construction) {
            case VALIDATED -> PurchaseNote.create(
                    PurchaseNoteId.create(exercise, number),
                    series,
                    dates(command.dates()),
                    references(command.references()),
                    provider(command.provider()),
                    commercialAgent(command.commercialAgent()),
                    paymentMethod(command.paymentMethod()),
                    billingType(command.billingType()),
                    taxConfiguration(command.taxConfiguration(), currency),
                    totals(command.totals(), currency),
                    shippingDetails(command.shippingDetails(), currency),
                    observations(command.observations()),
                    DocumentCurrency.create(currency, currencyDto.exchangeRate()),
                    lines(command.lines(), currency, construction));
            case BYPASS -> new PurchaseNote(
                    PurchaseNoteId.create(exercise, number),
                    series,
                    dates(command.dates()),
                    references(command.references()),
                    provider(command.provider()),
                    Optional.ofNullable(commercialAgent(command.commercialAgent())),
                    paymentMethod(command.paymentMethod()),
                    billingType(command.billingType()),
                    taxConfiguration(command.taxConfiguration(), currency),
                    totals(command.totals(), currency),
                    shippingDetails(command.shippingDetails(), currency),
                    observations(command.observations()),
                    DocumentCurrency.create(currency, currencyDto.exchangeRate()),
                    lines(command.lines(), currency, construction));
        };
    }

    // A currency the domain cannot resolve is a defect of the payload, so it is reported with the
    // malformed payload shape of the purchase module and never as a raw domain failure.
    private static Currency currency(PurchaseNoteCommand.Currency dto) {
        try {
            return Currency.fromCode(dto.currency());
        } catch (InvalidCurrencyException e) {
            throw new InvalidPurchaseNoteValueException("currency.currency", dto.currency(), "unknown value");
        }
    }

    private static DocumentDates dates(PurchaseNoteCommand.Dates dto) {
        if (dto == null) {
            return DocumentDates.create(null, null, null);
        }
        return DocumentDates.create(Date.of(dto.issueDate()), Date.of(dto.deliveryDate()),
                Date.of(dto.orderDate()));
    }

    private static References references(PurchaseNoteCommand.References dto) {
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

    private static PurchaseProvider provider(PurchaseNoteCommand.Provider dto) {
        if (dto == null) {
            return PurchaseProvider.create(null, null);
        }
        return PurchaseProvider.create(Code.create(dto.code()), TradeName.create(dto.tradeName()));
    }

    // A blank agent means "no agent assigned", so it maps to an absent agent instead of a name.
    private static AgentName commercialAgent(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return AgentName.create(raw);
    }

    private static PaymentMethod paymentMethod(PurchaseNoteCommand.PaymentMethod dto) {
        if (dto == null) {
            return null;
        }
        return PaymentMethod.create(
                PaymentMethodName.create(dto.paymentMethod()),
                PaymentDays.of(dto.paymentDays()),
                dto.intervalDays() == null ? null : PaymentIntervalDays.create(dto.intervalDays()),
                dto.numberOfPayments() == null ? null : NumberOfPayments.create(dto.numberOfPayments()));
    }

    private static BillingType billingType(String raw) {
        return raw == null ? null : enumValue(BillingType.class, raw, "billingType");
    }

    private static TaxConfiguration taxConfiguration(PurchaseNoteCommand.TaxConfiguration dto, Currency currency) {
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

    private static Map<ProductVatType, VatRate> vatRates(List<PurchaseNoteCommand.VatRate> dtos) {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        if (dtos == null) {
            return rates;
        }
        for (PurchaseNoteCommand.VatRate dto : dtos) {
            rates.put(vatType(dto.vatType(), "taxConfiguration.vatRates"), VatRate.create(dto.percentage()));
        }
        return rates;
    }

    private static Withholding withholding(PurchaseNoteCommand.Withholding dto, Currency currency) {
        if (dto == null) {
            return null;
        }
        return Withholding.create(
                WithholdingRate.of(dto.rate()),
                dto.base() == null ? null : Amount.create(dto.base(), currency),
                dto.amount() == null ? null : Amount.create(dto.amount(), currency));
    }

    private static DocumentTotals totals(PurchaseNoteCommand.Totals dto, Currency currency) {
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

    private static List<VatBreakdownLine> breakdown(List<PurchaseNoteCommand.BreakdownLine> dtos,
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

    private static ShippingDetails shippingDetails(PurchaseNoteCommand.ShippingDetails dto, Currency currency) {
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

    private static Carrier carrier(PurchaseNoteCommand.Carrier dto) {
        if (dto == null) {
            return null;
        }
        return Carrier.create(code(dto.code(), "shippingDetails.carrier.code"),
                ShippingServiceName.create(dto.name()));
    }

    // A code that is not a number is a defect of the payload, not a runtime failure of the parser.
    private static Code code(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidPurchaseNoteException(fieldName);
        }
        try {
            return Code.create(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            throw new InvalidPurchaseNoteValueException(fieldName, raw, "must be a number");
        }
    }

    private static Tracking tracking(PurchaseNoteCommand.Tracking dto) {
        if (dto == null) {
            return null;
        }
        return Tracking.create(dto.code(), dto.url());
    }

    private static DocumentObservations observations(PurchaseNoteCommand.Observations dto) {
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

    private static List<PurchaseNoteLine> lines(List<PurchaseNoteCommand.Line> dtos, Currency currency,
                                                 Construction construction) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream().map(dto -> line(dto, currency, construction)).toList();
    }

    private static PurchaseNoteLine line(PurchaseNoteCommand.Line dto, Currency currency,
                                         Construction construction) {
        Quantity quantity = Quantity.create(dto.quantity());
        LineNumber lineNumber = LineNumber.create(dto.lineNumber());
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

    private static LineCommercialPricing pricing(PurchaseNoteCommand.Pricing dto, Quantity quantity,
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

    private static LineDiscount discount(PurchaseNoteCommand.Discount dto, Currency currency) {
        if (dto == null) {
            return LineDiscount.none();
        }
        return switch (enumValue(LineDiscount.LineDiscountKind.class, dto.kind(), "pricing.discount.kind")) {
            case NONE -> LineDiscount.none();
            case PERCENTAGE_CASCADE -> LineDiscount.percentageCascade(dto.percentageSteps());
            case FIXED_AMOUNT -> LineDiscount.fixedAmount(Amount.create(dto.fixedAmount(), currency));
        };
    }

    private static LineTaxInfo taxInfo(PurchaseNoteCommand.TaxInfo dto) {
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

    private static List<LineBatchAllocation> batches(List<PurchaseNoteCommand.BatchAllocation> dtos) {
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
}
