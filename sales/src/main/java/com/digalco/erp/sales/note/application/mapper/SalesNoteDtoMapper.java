package com.digalco.erp.sales.note.application.mapper;

import com.digalco.erp.sales.note.application.dto.SalesNoteAddressDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteBatchAllocationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCarrierDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDiscountDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteShippingDetailsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTrackingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatRateDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWithholdingDto;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.BatchNumber;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineBatchAllocation;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyType;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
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
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SalesNoteDtoMapper {

    public SalesNote toDomain(SalesNoteDto dto) {
        // The document currency is resolved once and pushed down to every amount, because the
        // aggregate requires that every money of the note shares the currency of the document.
        SalesNoteCurrencyDto currencyDto = dto.currency();
        if (currencyDto == null) {
            throw new InvalidSalesNoteException("currency");
        }
        Currency currency = Currency.fromCode(currencyDto.currency());
        return SalesNote.create(
                Exercise.create(requireInt(dto.exercise(), "exercise")),
                BillingSeries.fromCode(requireInt(dto.series(), "series")),
                NoteNumber.create(requireInt(dto.number(), "number")),
                dates(dto.dates()),
                references(dto.references()),
                customer(dto.customer()),
                commercialAgent(dto.commercialAgent()),
                paymentMethod(dto.paymentMethod()),
                billingType(dto.billingType()),
                taxConfiguration(dto.taxConfiguration(), currency),
                totals(dto.totals(), currency),
                shippingDetails(dto.shippingDetails(), currency),
                observations(dto.observations()),
                DocumentCurrency.create(currency, currencyDto.exchangeRate()),
                lines(dto.lines(), currency));
    }

    private static DocumentDates dates(SalesNoteDatesDto dto) {
        if (dto == null) {
            return DocumentDates.create(null, null, null);
        }
        return DocumentDates.create(Date.of(dto.issueDate()), Date.of(dto.deliveryDate()),
                Date.of(dto.orderDate()));
    }

    private static References references(SalesNoteReferencesDto dto) {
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

    private static SalesCustomer customer(SalesNoteCustomerDto dto) {
        if (dto == null) {
            return SalesCustomer.create(null, null);
        }
        return SalesCustomer.create(Code.create(requireInt(dto.code(), "customer.code")),
                TradeName.create(dto.tradeName()));
    }

    // A blank agent means "no agent assigned", so it maps to an absent agent instead of a name.
    private static AgentName commercialAgent(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return AgentName.create(raw);
    }

    private static PaymentMethod paymentMethod(SalesNotePaymentMethodDto dto) {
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

    private static TaxConfiguration taxConfiguration(SalesNoteTaxConfigurationDto dto, Currency currency) {
        if (dto == null) {
            return TaxConfiguration.create(null, null, null, null);
        }
        return TaxConfiguration.create(
                VatRegime.of(dto.vatRegime()),
                enumValue(VatExemption.class, dto.vatExemption(), "taxConfiguration.vatExemption"),
                DocumentVatRates.create(vatRates(dto.vatRates())),
                withholding(dto.withholding(), currency));
    }

    private static Map<ProductVatType, VatRate> vatRates(List<SalesNoteVatRateDto> dtos) {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        if (dtos == null) {
            return rates;
        }
        for (SalesNoteVatRateDto dto : dtos) {
            rates.put(ProductVatType.fromCode(dto.vatType()), VatRate.create(dto.rate()));
        }
        return rates;
    }

    private static Withholding withholding(SalesNoteWithholdingDto dto, Currency currency) {
        if (dto == null) {
            return null;
        }
        return Withholding.create(
                WithholdingRate.of(dto.rate()),
                dto.base() == null ? null : Amount.create(dto.base(), currency),
                dto.amount() == null ? null : Amount.create(dto.amount(), currency));
    }

    private static DocumentTotals totals(SalesNoteTotalsDto dto, Currency currency) {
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

    private static List<VatBreakdownLine> breakdown(List<SalesNoteVatBreakdownLineDto> dtos, Currency currency) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream()
                .map(dto -> VatBreakdownLine.create(
                        ProductVatType.fromCode(dto.vatType()),
                        VatRate.create(dto.percentage()),
                        Amount.create(dto.taxableBase(), currency),
                        Amount.create(dto.taxAmount(), currency),
                        Amount.create(dto.totalAmount(), currency)))
                .toList();
    }

    private static ShippingDetails shippingDetails(SalesNoteShippingDetailsDto dto, Currency currency) {
        if (dto == null) {
            return null;
        }
        return ShippingDetails.create(
                enumValue(TransportType.class, dto.transportType(), "shippingDetails.transportType"),
                address(dto.deliveryAddress()),
                carrier(dto.carrier()),
                dto.packageCount() == null ? null : PackageCount.create(dto.packageCount()),
                dto.weight() == null ? null : Weight.create(dto.weight()),
                tracking(dto.tracking()),
                dto.freightCost() == null ? null : Amount.create(dto.freightCost(), currency));
    }

    private static Address address(SalesNoteAddressDto dto) {
        if (dto == null) {
            return Address.create(null, null, null, null, null, null, null, null, null, null);
        }
        return Address.create(dto.streetType(), dto.streetName(), dto.streetNumber(), dto.floor(),
                dto.apartment(), dto.city(), dto.postalCode(), dto.province(),
                dto.country() == null ? null : dto.country().countryCode(),
                dto.country() == null ? null : dto.country().name());
    }

    private static Carrier carrier(SalesNoteCarrierDto dto) {
        if (dto == null) {
            return null;
        }
        return Carrier.create(Code.create(requireInt(dto.code(), "carrier.code")),
                ShippingServiceName.create(dto.name()));
    }

    private static Tracking tracking(SalesNoteTrackingDto dto) {
        if (dto == null) {
            return null;
        }
        return Tracking.create(dto.code(), dto.url());
    }

    private static DocumentObservations observations(SalesNoteObservationsDto dto) {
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

    private static List<SalesNoteLine> lines(List<SalesNoteLineDto> dtos, Currency currency) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream().map(dto -> line(dto, currency)).toList();
    }

    private static SalesNoteLine line(SalesNoteLineDto dto, Currency currency) {
        Quantity quantity = Quantity.create(dto.quantity());
        return SalesNoteLine.create(
                hierarchy(dto.hierarchy()),
                ProductSku.create(dto.sku()),
                LineDescription.create(dto.description()),
                Weight.create(dto.weight()),
                dto.intrastatCode() == null ? null : IntrastatCode.create(dto.intrastatCode()),
                quantity,
                warranty(dto.warranty()),
                pricing(dto.pricing(), quantity, currency),
                taxInfo(dto.taxInfo()),
                serialNumbers(dto.serialNumbers()),
                batches(dto.batches()));
    }

    private static LineHierarchy hierarchy(SalesNoteLineHierarchyDto dto) {
        if (dto == null) {
            return LineHierarchy.create(null, null, null, false);
        }
        int lineNumber = requireInt(dto.lineNumber(), "lineNumber");
        LineNumber parent = dto.parentLineNumber() == null ? null : LineNumber.create(dto.parentLineNumber());
        return switch (enumValue(LineRole.class, dto.role(), "lines.hierarchy.role")) {
            case STANDALONE -> LineHierarchy.standalone(LineNumber.create(lineNumber));
            case PACK_HEADER -> LineHierarchy.packHeader(LineNumber.create(lineNumber));
            case PACK_COMPONENT -> LineHierarchy.packComponent(LineNumber.create(lineNumber), parent,
                    dto.mainComponent() != null && dto.mainComponent());
            case WORKSHOP_EXTENSION -> LineHierarchy.workshopExtension(LineNumber.create(lineNumber), parent);
            case WARRANTY_EXTENSION -> LineHierarchy.warrantyExtension(LineNumber.create(lineNumber), parent);
        };
    }

    private static WarrantyCoverage warranty(SalesNoteWarrantyDto dto) {
        if (dto == null) {
            return WarrantyCoverage.create(null, 0);
        }
        int days = dto.days() == null ? 0 : dto.days();
        return WarrantyCoverage.create(enumValue(WarrantyType.class, dto.type(), "warranty.type"), days);
    }

    private static LineCommercialPricing pricing(SalesNoteLinePricingDto dto, Quantity quantity,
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

    private static LineDiscount discount(SalesNoteLineDiscountDto dto, Currency currency) {
        if (dto == null) {
            return LineDiscount.none();
        }
        return switch (enumValue(LineDiscount.LineDiscountKind.class, dto.kind(), "pricing.discount.kind")) {
            case NONE -> LineDiscount.none();
            case PERCENTAGE_CASCADE -> LineDiscount.percentageCascade(dto.percentageSteps());
            case FIXED_AMOUNT -> LineDiscount.fixedAmount(Amount.create(dto.fixedAmount(), currency));
        };
    }

    private static LineTaxInfo taxInfo(SalesNoteLineTaxInfoDto dto) {
        if (dto == null) {
            // The tax block of a line is mandatory in the contract, in the domain and in the VO, so
            // a line without it is a payload defect: it would be written with an empty category and
            // it would hide a missing fiscal classification.
            throw new InvalidSalesNoteException("lines.taxInfo");
        }
        return LineTaxInfo.create(ProductVatType.fromCode(dto.vatType()), VatRate.create(dto.vatRate()));
    }

    private static List<SerialNumber> serialNumbers(List<String> dtos) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream().map(SerialNumber::create).toList();
    }

    private static List<LineBatchAllocation> batches(List<SalesNoteBatchAllocationDto> dtos) {
        if (dtos == null) {
            return List.of();
        }
        return dtos.stream()
                .map(dto -> LineBatchAllocation.create(BatchNumber.create(dto.batchNumber()),
                        Quantity.create(dto.quantity())))
                .toList();
    }

    // A boxed scalar that arrives null is a payload defect, so it is reported as a domain error
    // instead of a NullPointerException.
    private static int requireInt(Integer value, String fieldName) {
        if (value == null) {
            throw new InvalidSalesNoteException(fieldName);
        }
        return value;
    }

    // A code or a name that the domain cannot resolve is a payload defect too, reported with the
    // same error shape as the factories that resolve a code (BillingSeries.fromCode), so the HTTP
    // edge never has to deal with a raw IllegalArgumentException.
    private static <E extends Enum<E>> E enumValue(Class<E> type, String raw, String fieldName) {
        if (raw == null) {
            throw new InvalidSalesNoteException(fieldName);
        }
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException e) {
            throw new InvalidSalesNoteValueException(fieldName, raw, "unknown value");
        }
    }
}
