package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The command of a purchase note: the payload of Datom translated into the shape of the aggregate.
// The nested records keep the file count sane and mirror the structure of the HTTP contract.
public record PurchaseNoteCommand(
        int exercise,
        String series,
        int number,
        Dates dates,
        References references,
        Provider provider,
        String commercialAgent,
        PaymentMethod paymentMethod,
        String billingType,
        TaxConfiguration taxConfiguration,
        Totals totals,
        ShippingDetails shippingDetails,
        Observations observations,
        Currency currency,
        List<Line> lines) {

    public PurchaseNoteCommand {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public record Dates(LocalDate issueDate, LocalDate deliveryDate, LocalDate orderDate) {
    }

    public record References(String orderReference, String customerOrderReference, String webOrderReference) {
    }

    public record Provider(int code, String tradeName) {
    }

    public record PaymentMethod(String paymentMethod, List<Integer> paymentDays, Integer intervalDays,
                                 Integer numberOfPayments) {
    }

    public record TaxConfiguration(String vatRegime, String vatExemption, List<VatRate> vatRates,
                                    Withholding withholding) {
    }

    public record VatRate(String vatType, BigDecimal percentage) {
    }

    public record Withholding(BigDecimal rate, BigDecimal base, BigDecimal amount) {
    }

    public record Totals(BigDecimal taxableBase, BigDecimal taxAmount, BigDecimal withholdingAmount,
                         BigDecimal total, List<BreakdownLine> breakdown) {
    }

    public record BreakdownLine(String vatType, BigDecimal percentage, BigDecimal taxableBase,
                                BigDecimal taxAmount, BigDecimal totalAmount) {
    }

    public record ShippingDetails(String transportType, Carrier carrier, BigDecimal weight, Tracking tracking,
                                  BigDecimal freightCost) {
    }

    public record Carrier(String code, String name) {
    }

    public record Tracking(String code, String url) {
    }

    public record Observations(String publicObservations, String internalObservations) {
    }

    public record Currency(String currency, BigDecimal exchangeRate) {
    }

    public record Line(int lineNumber, String sku, String description, BigDecimal weight, BigDecimal quantity,
                       Integer warrantyDays, Pricing pricing, TaxInfo taxInfo,
                       List<String> serialNumbers, List<BatchAllocation> batches) {
    }

    public record Pricing(BigDecimal unitCost, BigDecimal unitPrice, Discount discount) {
    }

    public record Discount(String kind, List<BigDecimal> percentageSteps, BigDecimal fixedAmount) {
    }

    public record TaxInfo(String vatType, BigDecimal vatRate) {
    }

    public record BatchAllocation(String batchNumber, BigDecimal quantity) {
    }
}
