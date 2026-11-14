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
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineBatchAllocation;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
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
import com.digalco.erp.shared.application.dto.CountryDto;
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
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class SalesNoteDtoMapper {

    public SalesNote toDomain(SalesNoteDto dto) {
        // The document currency is resolved once and pushed down to every amount, because the
        // aggregate requires that every money of the note shares the currency of the document.
        SalesNoteCurrencyDto currencyDto = dto.currency();
        if (currencyDto == null) {
            throw new InvalidSalesNoteException("currency");
        }
        Currency currency = Currency.fromCode(currencyDto.currency());
        // The identity is built before the aggregate, but the three values are resolved in the
        // same order as before: the exercise, then the series, then the number, so a payload
        // with two defects keeps reporting the same field.
        Exercise exercise = Exercise.create(requireInt(dto.exercise(), "exercise"));
        BillingSeries series = enumValue(BillingSeries.class, dto.series(), "series");
        NoteNumber number = NoteNumber.create(requireInt(dto.number(), "number"));
        return SalesNote.create(
                SalesNoteId.create(exercise, number),
                series,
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

    // The inverse direction: the aggregate becomes the DTO of the contract. The snapshot is
    // deliberately relaxed (ADR-007), so every value is read through its accessor and an absent
    // value becomes a null instead of an exception.
    public SalesNoteDto toDto(SalesNote note) {
        if (note == null) {
            return null;
        }
        SalesNoteId id = note.id();
        return new SalesNoteDto(
                exercise(id == null ? null : id.exercise()),
                series(note.series()),
                number(id == null ? null : id.number()),
                dates(note.dates()),
                references(note.references()),
                customer(note.customer()),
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

    private static Integer exercise(Exercise exercise) {
        return exercise == null ? null : exercise.value();
    }

    private static String series(BillingSeries series) {
        return series == null ? null : series.name();
    }

    private static Integer number(NoteNumber number) {
        return number == null ? null : number.value();
    }

    private static SalesNoteDatesDto dates(DocumentDates dates) {
        if (dates == null) {
            return null;
        }
        return new SalesNoteDatesDto(date(dates.issueDate()), date(dates.deliveryDate()),
                date(dates.orderDate()));
    }

    private static LocalDate date(Date date) {
        return date == null ? null : date.value();
    }

    private static SalesNoteReferencesDto references(References references) {
        if (references == null) {
            return null;
        }
        return new SalesNoteReferencesDto(reference(references.orderReference()),
                reference(references.customerOrderReference()), reference(references.webOrderReference()));
    }

    private static String reference(NoteReference reference) {
        return reference == null ? null : reference.value();
    }

    private static SalesNoteCustomerDto customer(SalesCustomer customer) {
        if (customer == null) {
            return null;
        }
        return new SalesNoteCustomerDto(
                customer.code() == null ? null : customer.code().value(),
                customer.tradeName() == null ? null : customer.tradeName().value());
    }

    private static String commercialAgent(Optional<AgentName> commercialAgent) {
        if (commercialAgent == null) {
            return null;
        }
        return commercialAgent.map(AgentName::value).orElse(null);
    }

    private static SalesNotePaymentMethodDto paymentMethod(PaymentMethod paymentMethod) {
        if (paymentMethod == null) {
            return null;
        }
        return new SalesNotePaymentMethodDto(
                paymentMethod.paymentMethod() == null ? null : paymentMethod.paymentMethod().value(),
                paymentDays(paymentMethod.paymentDays()),
                paymentMethod.intervalDays() == null ? null : paymentMethod.intervalDays().value(),
                paymentMethod.numberOfPayments() == null ? null : paymentMethod.numberOfPayments().value());
    }

    private static List<Integer> paymentDays(PaymentDays paymentDays) {
        if (paymentDays == null) {
            return null;
        }
        return paymentDays.days().stream().map(PaymentDay::value).toList();
    }

    private static String billingType(BillingType billingType) {
        return billingType == null ? null : billingType.name();
    }

    private static SalesNoteTaxConfigurationDto taxConfiguration(TaxConfiguration taxConfiguration) {
        if (taxConfiguration == null) {
            return null;
        }
        return new SalesNoteTaxConfigurationDto(
                taxConfiguration.vatRegime() == null ? null : taxConfiguration.vatRegime().code(),
                taxConfiguration.vatExemption() == null ? null : taxConfiguration.vatExemption().name(),
                vatRates(taxConfiguration.documentVatRates()),
                withholding(taxConfiguration.withholding()));
    }

    private static List<SalesNoteVatRateDto> vatRates(DocumentVatRates documentVatRates) {
        if (documentVatRates == null) {
            return null;
        }
        Map<ProductVatType, VatRate> rates = documentVatRates.rates();
        if (rates == null) {
            return List.of();
        }
        List<SalesNoteVatRateDto> dtos = new ArrayList<>(rates.size());
        for (Map.Entry<ProductVatType, VatRate> entry : rates.entrySet()) {
            dtos.add(new SalesNoteVatRateDto(entry.getKey() == null ? null : entry.getKey().name(),
                    entry.getValue() == null ? null : entry.getValue().value()));
        }
        return dtos;
    }

    private static SalesNoteWithholdingDto withholding(Withholding withholding) {
        if (withholding == null) {
            return null;
        }
        return new SalesNoteWithholdingDto(
                withholding.rate() == null ? null : withholding.rate().value(),
                amount(withholding.base()),
                amount(withholding.amount()));
    }

    private static SalesNoteTotalsDto totals(DocumentTotals totals) {
        if (totals == null) {
            return null;
        }
        return new SalesNoteTotalsDto(
                amount(totals.taxableBase()),
                amount(totals.taxAmount()),
                amount(totals.withholdingAmount()),
                amount(totals.total()),
                breakdown(totals.breakdown()));
    }

    private static List<SalesNoteVatBreakdownLineDto> breakdown(List<VatBreakdownLine> lines) {
        if (lines == null) {
            return null;
        }
        List<SalesNoteVatBreakdownLineDto> dtos = new ArrayList<>(lines.size());
        for (VatBreakdownLine line : lines) {
            if (line == null) {
                continue;
            }
            dtos.add(new SalesNoteVatBreakdownLineDto(
                    line.vatType() == null ? null : line.vatType().name(),
                    line.percentage() == null ? null : line.percentage().value(),
                    amount(line.taxableBase()),
                    amount(line.taxAmount()),
                    amount(line.totalAmount())));
        }
        return dtos;
    }

    private static SalesNoteShippingDetailsDto shippingDetails(ShippingDetails shippingDetails) {
        if (shippingDetails == null) {
            return null;
        }
        return new SalesNoteShippingDetailsDto(
                shippingDetails.transportType() == null ? null : shippingDetails.transportType().name(),
                address(shippingDetails.deliveryAddress()),
                carrier(shippingDetails.carrier()),
                shippingDetails.packageCount() == null ? null : shippingDetails.packageCount().value(),
                shippingDetails.weight() == null ? null : shippingDetails.weight().kilograms(),
                tracking(shippingDetails.tracking()),
                amount(shippingDetails.freightCost()));
    }

    private static SalesNoteAddressDto address(Address address) {
        if (address == null) {
            return null;
        }
        return new SalesNoteAddressDto(
                address.streetType() == null ? null : address.streetType().value(),
                address.streetName() == null ? null : address.streetName().value(),
                address.streetNumber() == null ? null : address.streetNumber().value(),
                address.floor() == null ? null : address.floor().value(),
                address.apartment() == null ? null : address.apartment().value(),
                address.city() == null ? null : address.city().value(),
                address.postalCode() == null ? null : address.postalCode().value(),
                address.province() == null ? null : address.province().value(),
                country(address.country()));
    }

    // The country of an address carries its code and its name, but a legacy row may carry the
    // name without the code, so the code is read defensively.
    private static CountryDto country(Country country) {
        if (country == null) {
            return null;
        }
        if (country.code() == null) {
            return new CountryDto(null, country.name());
        }
        return CountryDto.from(country);
    }

    private static SalesNoteCarrierDto carrier(Carrier carrier) {
        if (carrier == null) {
            return null;
        }
        return new SalesNoteCarrierDto(
                carrier.code() == null ? null : carrier.code().value(),
                carrier.name() == null ? null : carrier.name().value());
    }

    private static SalesNoteTrackingDto tracking(Tracking tracking) {
        if (tracking == null) {
            return null;
        }
        return new SalesNoteTrackingDto(tracking.code(), tracking.url());
    }

    private static SalesNoteObservationsDto observations(DocumentObservations observations) {
        if (observations == null) {
            return null;
        }
        return new SalesNoteObservationsDto(
                observations.publicObservations() == null ? null : observations.publicObservations().value(),
                observations.internalObservations() == null ? null : observations.internalObservations().value());
    }

    private static SalesNoteCurrencyDto currency(DocumentCurrency currency) {
        if (currency == null) {
            return null;
        }
        return new SalesNoteCurrencyDto(
                currency.currency() == null ? null : currency.currency().name(),
                currency.exchangeRate() == null ? null : currency.exchangeRate().rate());
    }

    private static List<SalesNoteLineDto> lines(List<SalesNoteLine> lines) {
        if (lines == null) {
            return List.of();
        }
        return lines.stream().map(SalesNoteDtoMapper::line).toList();
    }

    private static SalesNoteLineDto line(SalesNoteLine line) {
        if (line == null) {
            return null;
        }
        return new SalesNoteLineDto(
                hierarchy(line.hierarchy()),
                line.sku() == null ? null : line.sku().value(),
                line.description() == null ? null : line.description().value(),
                line.weight() == null ? null : line.weight().kilograms(),
                line.intrastatCode() == null ? null : line.intrastatCode().map(IntrastatCode::value).orElse(null),
                line.quantity() == null ? null : line.quantity().value(),
                warranty(line.warranty()),
                pricing(line.pricing()),
                taxInfo(line.taxInfo()),
                serialNumberValues(line.serialNumbers()),
                batchAllocations(line.batches()));
    }

    private static SalesNoteLineHierarchyDto hierarchy(LineHierarchy hierarchy) {
        if (hierarchy == null) {
            return null;
        }
        return new SalesNoteLineHierarchyDto(
                hierarchy.lineNumber() == null ? null : hierarchy.lineNumber().value(),
                hierarchy.role() == null ? null : hierarchy.role().name(),
                hierarchy.parentLineNumber() == null ? null
                        : hierarchy.parentLineNumber().map(LineNumber::value).orElse(null),
                hierarchy.isMainComponent());
    }

    private static SalesNoteWarrantyDto warranty(WarrantyCoverage warranty) {
        if (warranty == null) {
            return null;
        }
        return new SalesNoteWarrantyDto(warranty.type() == null ? null : warranty.type().name(), warranty.days());
    }

    private static SalesNoteLinePricingDto pricing(LineCommercialPricing pricing) {
        if (pricing == null) {
            return null;
        }
        return new SalesNoteLinePricingDto(
                amount(pricing.unitCost()),
                amount(pricing.unitPrice()),
                discount(pricing.discount()));
    }

    private static SalesNoteLineDiscountDto discount(LineDiscount discount) {
        if (discount == null) {
            return null;
        }
        return new SalesNoteLineDiscountDto(
                discount.kind() == null ? null : discount.kind().name(),
                discount.percentageSteps(),
                amount(discount.fixedAmount()));
    }

    private static SalesNoteLineTaxInfoDto taxInfo(LineTaxInfo taxInfo) {
        if (taxInfo == null) {
            return null;
        }
        return new SalesNoteLineTaxInfoDto(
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

    private static List<SalesNoteBatchAllocationDto> batchAllocations(List<LineBatchAllocation> batches) {
        if (batches == null) {
            return List.of();
        }
        List<SalesNoteBatchAllocationDto> dtos = new ArrayList<>(batches.size());
        for (LineBatchAllocation batch : batches) {
            if (batch == null) {
                continue;
            }
            dtos.add(new SalesNoteBatchAllocationDto(
                    batch.batchNumber() == null ? null : batch.batchNumber().value(),
                    batch.quantity() == null ? null : batch.quantity().value()));
        }
        return dtos;
    }

    private static BigDecimal amount(Amount amount) {
        return amount == null ? null : amount.value();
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
            rates.put(ProductVatType.parse(dto.vatType()), VatRate.create(dto.rate()));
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
                        ProductVatType.parse(dto.vatType()),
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
        return LineTaxInfo.create(ProductVatType.parse(dto.vatType()), VatRate.create(dto.vatRate()));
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
    // same error shape as the factories that resolve a code (BillingSeries), so the HTTP
    // edge never has to deal with a raw IllegalArgumentException.
    // The wire token of an enum is the name of its constant (ADR-041), and Datom may send it in
    // any case, so the token is normalized before it is resolved. The tolerance lives here, at the
    // REST boundary, and not in the domain enums: they know nothing about the wire format.
    private static <E extends Enum<E>> E enumValue(Class<E> type, String raw, String fieldName) {
        if (raw == null) {
            throw new InvalidSalesNoteException(fieldName);
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidSalesNoteValueException(fieldName, raw, "unknown value");
        }
    }
}
