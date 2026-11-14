package com.digalco.erp.purchase.application.mapper;

import com.digalco.erp.purchase.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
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
import com.digalco.erp.purchase.domain.model.vo.VatRate;
import com.digalco.erp.purchase.domain.model.vo.Withholding;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The translation of the rehydrated aggregate into the DTO of the contract. The snapshot is
// deliberately relaxed (ADR-007), so every value is read through its accessor and an absent
// value becomes a null instead of an exception.
public final class PurchaseNoteDtoMapper {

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
