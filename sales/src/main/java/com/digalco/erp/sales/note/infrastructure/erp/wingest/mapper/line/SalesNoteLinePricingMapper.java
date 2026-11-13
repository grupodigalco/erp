package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityPricing;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteCurrencyConversion;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency.SalesNoteForeignCurrencyMapper;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.ProductVatTypeColumnTranslator;

import java.math.BigDecimal;
import java.util.List;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class SalesNoteLinePricingMapper {

    // The precision of the intermediate division of a discount step. It is a computation
    // precision, not a scale of a stored value: the percentage written in the column carries two
    // decimals and the amounts carry the money scale (ADR-054).
    private static final int DIVISION_PRECISION = 10;

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private SalesNoteLinePricingMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note) {
        SalesNoteLineEntityPricing target = entity.getPricing();
        LineCommercialPricing pricing = line == null ? null : line.pricing();
        // The columns without the "div" suffix hold the amounts of the base currency, exactly like
        // the columns of the header (D8): the document amount divided by the exchange rate.
        BigDecimal exchangeRate = note == null || note.currency() == null
                ? null
                : note.currency().exchangeRate().rate();
        target.setPreven(baseAmount(pricing == null ? null : pricing.unitPrice(), exchangeRate));
        target.setPrecos(baseAmount(pricing == null ? null : pricing.unitCost(), exchangeRate));
        target.setTandto(discountPercentage(pricing));
        target.setSubtot(baseAmount(pricing == null ? null : pricing.lineTotal(), exchangeRate));
        target.setNeto(baseAmount(pricing == null ? null : pricing.lineTotal(), exchangeRate));
        // A line without a VAT category writes an empty column, exactly like the legacy rows do,
        // and the translator owns the physical code of the category.
        ProductVatType vatType = line == null || line.taxInfo() == null ? null : line.taxInfo().vatType();
        target.setTipivaart(vatType == null ? "" : ProductVatTypeColumnTranslator.toColumn(vatType));
    }

    public static LineCommercialPricing toDomainPricing(SalesNoteLineEntity entity, Currency currency,
                                                        BigDecimal exchangeRate) {
        SalesNoteLineEntityPricing pricing = entity.getPricing();
        Currency documentCurrency = currency == null ? Currency.EUR : currency;
        // The columns without the "div" suffix hold the amounts of the base currency and the "div"
        // columns hold the amounts of the document currency. The currency of the document decides
        // which group owns the amounts, exactly like the header does.
        BigDecimal baseUnitPrice = documentAmount(pricing.getPreven(), exchangeRate);
        BigDecimal baseLineTotal = firstPresent(documentAmount(pricing.getSubtot(), exchangeRate),
                documentAmount(pricing.getNeto(), exchangeRate));
        // The unit cost has no counterpart in the "div" group, so the base column owns it.
        BigDecimal unitCost = documentAmount(pricing.getPrecos(), exchangeRate);
        BigDecimal unitPrice = SalesNoteForeignCurrencyMapper.toDomainAmount(documentCurrency, baseUnitPrice,
                legacyAmount(baseUnitPrice, entity.getTraceability().getPrediv()));
        BigDecimal lineTotal = SalesNoteForeignCurrencyMapper.toDomainAmount(documentCurrency, baseLineTotal,
                legacyAmount(baseLineTotal, entity.getTraceability().getSubtotdiv()));
        BigDecimal total = lineTotal == null ? BigDecimal.ZERO : lineTotal;
        BigDecimal cost = unitCost == null ? BigDecimal.ZERO : unitCost;
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        // The read path uses the bypass constructors: a legacy row must never fail the
        // rehydration because of an amount or a discount (ADR-007).
        return new LineCommercialPricing(
                new Amount(DecimalScales.scale(cost, DecimalScales.MONEY_SCALE), currency),
                new Amount(DecimalScales.scale(price, DecimalScales.MONEY_SCALE), currency),
                toDomainDiscount(pricing.getTandto()),
                new Amount(DecimalScales.scale(total, DecimalScales.MONEY_SCALE), currency));
    }

    // A legacy row written by an older bridge version holds no amount in the "div" columns, so the
    // base column is the fallback of the foreign currency amount.
    private static BigDecimal legacyAmount(BigDecimal baseAmount, BigDecimal foreignAmount) {
        return foreignAmount == null ? baseAmount : foreignAmount;
    }

    private static BigDecimal firstPresent(BigDecimal... candidates) {
        for (BigDecimal candidate : candidates) {
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    // The line table stores the VAT category but not the rate of the line: the rate lives in the
    // header, so the caller passes the tax configuration of the header. Without it the line carries
    // the zero rate.
    public static LineTaxInfo toDomainTaxInfo(SalesNoteLineEntity entity, TaxConfiguration taxConfiguration) {
        ProductVatType vatType = ProductVatTypeColumnTranslator.toDomain(entity.getPricing().getTipivaart())
                .orElse(null);
        VatRate vatRate = taxConfiguration == null ? VatRate.zero() : taxConfiguration.rateFor(vatType);
        // The read path uses the bypass constructor: a legacy row without a VAT category must not
        // break the rehydration (ADR-007).
        return new LineTaxInfo(vatType, vatRate);
    }

    private static BigDecimal amount(Amount value) {
        if (value == null || value.value() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return DecimalScales.scale(value.value(), DecimalScales.COLUMN_SCALE);
    }

    // The base currency amount of the line: the document amount divided by the exchange rate.
    private static BigDecimal baseAmount(Amount documentAmount, BigDecimal exchangeRate) {
        BigDecimal value = amount(documentAmount);
        return SalesNoteCurrencyConversion.toBaseCurrency(value, exchangeRate,
                DecimalScales.COLUMN_SCALE);
    }

    // The document currency amount of a column that stores the base currency. Without an exchange
    // rate no conversion is possible, so the stored amount is kept as it is.
    private static BigDecimal documentAmount(BigDecimal baseAmount, BigDecimal exchangeRate) {
        if (baseAmount == null) {
            return null;
        }
        return SalesNoteCurrencyConversion.toDocumentCurrency(baseAmount, exchangeRate,
                DecimalScales.COLUMN_SCALE);
    }

    // TANDTO is a percentage, so only a percentage discount can be written in it: a fixed amount
    // discount has no percentage and is written as zero instead of an invented figure.
    private static BigDecimal discountPercentage(LineCommercialPricing pricing) {
        if (pricing == null || pricing.discount() == null) {
            return DecimalScales.zero(SalesNoteDefaults.DISCOUNT_PERCENTAGE_SCALE);
        }
        LineDiscount discount = pricing.discount();
        if (discount.kind() != LineDiscount.LineDiscountKind.PERCENTAGE_CASCADE) {
            return DecimalScales.zero(SalesNoteDefaults.DISCOUNT_PERCENTAGE_SCALE);
        }
        BigDecimal remaining = BigDecimal.ONE;
        for (BigDecimal step : discount.percentageSteps()) {
            remaining = remaining.multiply(BigDecimal.ONE.subtract(
                    step.divide(HUNDRED, DIVISION_PRECISION, DecimalScales.ROUNDING_MODE)));
        }
        return DecimalScales.scale(BigDecimal.ONE.subtract(remaining).multiply(HUNDRED),
                SalesNoteDefaults.DISCOUNT_PERCENTAGE_SCALE);
    }

    private static LineDiscount toDomainDiscount(BigDecimal percentage) {
        if (percentage == null || percentage.signum() <= 0) {
            return LineDiscount.none();
        }
        return new LineDiscount(LineDiscount.LineDiscountKind.PERCENTAGE_CASCADE,
                List.of(percentage), null);
    }
}
