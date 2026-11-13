package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.totals;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityForeignCurrency;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTotals;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteCurrencyConversion;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteVatTramos;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency.SalesNoteForeignCurrencyMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax.SalesNoteTaxConfigurationMapper;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class SalesNoteTotalsMapper {

    private SalesNoteTotalsMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        writeTotals(entity, note);
    }

    // The totals are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        writeTotals(entity, note);
    }

    private static void writeTotals(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityTotals target = entity.getTotals();
        DocumentTotals totals = note.totals();
        BigDecimal exchangeRate = note.currency() == null ? null : note.currency().exchangeRate().rate();

        target.setNeto(toBaseCurrency(totals.taxableBase().value(), exchangeRate));
        target.setTotcos(toBaseCurrency(totalCost(note), exchangeRate));
        // The domain does not transport a global discount amount.
        target.setImpdespro(DecimalScales.zero(DecimalScales.COLUMN_SCALE));

        BigDecimal[] bases = SalesNoteVatTramos.taxableBasesByTramo(totals.breakdown());
        BigDecimal[] taxes = SalesNoteVatTramos.taxAmountsByTramo(totals.breakdown());
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            setImpbas(target, tramo, toBaseCurrency(bases[tramo - 1], exchangeRate));
            setImpiva(target, tramo, toBaseCurrency(taxes[tramo - 1], exchangeRate));
            // The domain does not model the equivalence surcharge: it is written as zero (D4).
            setImprec(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        }

        Withholding withholding = note.taxConfiguration() == null ? null : note.taxConfiguration().withholding();
        target.setTanirpf(withholding == null || withholding.rate() == null || withholding.rate().value() == null
                ? DecimalScales.zero(SalesNoteDefaults.WITHHOLDING_RATE_SCALE)
                : DecimalScales.scale(withholding.rate().value(),
                        SalesNoteDefaults.WITHHOLDING_RATE_SCALE));
        target.setImpbasirpf(withholding == null || withholding.base() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : toBaseCurrency(withholding.base().value(), exchangeRate));
        target.setImpirpf(withholding == null || withholding.amount() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : toBaseCurrency(withholding.amount().value(), exchangeRate));

        target.setTotfac(toBaseCurrency(totals.total().value(), exchangeRate));
    }

    public static DocumentTotals toDomain(SalesNoteEntityTotals totals,
                                          SalesNoteEntityForeignCurrency foreignCurrency,
                                          SalesNoteEntityTaxConfiguration taxConfiguration,
                                          Currency currency,
                                          Withholding withholding) {
        List<VatBreakdownLine> breakdown = new ArrayList<>();
        BigDecimal taxableBase = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            BigDecimal base = scaledAmount(SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                    getImpbas(totals, tramo), getImpbasDiv(foreignCurrency, tramo)));
            BigDecimal tax = scaledAmount(SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                    getImpiva(totals, tramo), getImpivaDiv(foreignCurrency, tramo)));
            taxableBase = taxableBase.add(base);
            taxAmount = taxAmount.add(tax);
            if (base.signum() == 0 && tax.signum() == 0) {
                continue;
            }
            ProductVatType vatType = SalesNoteVatTramos.typeOf(tramo);
            BigDecimal rate = SalesNoteTaxConfigurationMapper.toDomainTaxPercentage(taxConfiguration, tramo);
            breakdown.add(new VatBreakdownLine(vatType,
                    new VatRate(rate == null ? BigDecimal.ZERO : rate.setScale(2, RoundingMode.HALF_UP)),
                    amount(base, currency),
                    amount(tax, currency),
                    amount(base.add(tax), currency)));
        }
        BigDecimal total = scaledAmount(SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                totals.getTotfac(), getTotdiv(foreignCurrency)));
        BigDecimal withholdingAmount = withholding == null || withholding.amount() == null
                ? BigDecimal.ZERO
                : withholding.amount().value();
        return new DocumentTotals(
                amount(taxableBase, currency),
                amount(taxAmount, currency),
                amount(withholdingAmount, currency),
                amount(total, currency),
                breakdown);
    }

    public static Withholding toDomainWithholding(SalesNoteEntityTotals totals,
                                                   SalesNoteEntityForeignCurrency foreignCurrency,
                                                   Currency currency) {
        BigDecimal rate = totals.getTanirpf();
        if (rate == null || rate.signum() == 0) {
            return null;
        }
        BigDecimal base = scaledAmount(SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                totals.getImpbasirpf(), getIbirpfdiv(foreignCurrency)));
        BigDecimal amount = scaledAmount(SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                totals.getImpirpf(), getImpirpfdiv(foreignCurrency)));
        return new Withholding(
                // ADR-007 bypass: the rate comes from an already persisted row, so a legacy value
                // outside 0..100 is rehydrated verbatim — the read path never throws.
                new WithholdingRate(rate.setScale(2, RoundingMode.HALF_UP)),
                base == null ? null : amount(base, currency),
                amount == null ? null : amount(amount, currency));
    }

    // The total cost is the only cost the domain knows: the unit cost of every line times its
    // quantity (risk R6).
    private static BigDecimal totalCost(SalesNote note) {
        BigDecimal total = BigDecimal.ZERO;
        for (SalesNoteLine line : note.lines()) {
            LineCommercialPricing pricing = line.pricing();
            Quantity quantity = line.quantity();
            if (pricing == null || pricing.unitCost() == null || quantity == null) {
                continue;
            }
            total = total.add(pricing.unitCost().value().multiply(quantity.value()));
        }
        return total;
    }

    private static BigDecimal toBaseCurrency(BigDecimal documentAmount, BigDecimal exchangeRate) {
        return SalesNoteCurrencyConversion.toBaseCurrency(documentAmount, exchangeRate,
                DecimalScales.COLUMN_SCALE);
    }

    private static BigDecimal scaledAmount(BigDecimal columnValue) {
        if (columnValue == null) {
            return BigDecimal.ZERO;
        }
        return columnValue.setScale(2, RoundingMode.HALF_UP);
    }

    private static Amount amount(BigDecimal value, Currency currency) {
        // ADR-007 bypass: the amounts come from already persisted rows, so a legacy negative value
        // is rehydrated verbatim — the read path never throws.
        return new Amount(value.setScale(2, RoundingMode.HALF_UP), currency);
    }

    private static void setImpbas(SalesNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpbas1(value);
            case 2 -> target.setImpbas2(value);
            case 3 -> target.setImpbas3(value);
            case 4 -> target.setImpbas4(value);
            default -> target.setImpbas5(value);
        }
    }

    private static void setImpiva(SalesNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpiva1(value);
            case 2 -> target.setImpiva2(value);
            case 3 -> target.setImpiva3(value);
            case 4 -> target.setImpiva4(value);
            default -> target.setImpiva5(value);
        }
    }

    private static void setImprec(SalesNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImprec1(value);
            case 2 -> target.setImprec2(value);
            case 3 -> target.setImprec3(value);
            case 4 -> target.setImprec4(value);
            default -> target.setImprec5(value);
        }
    }

    private static BigDecimal getImpbas(SalesNoteEntityTotals totals, int tramo) {
        return switch (tramo) {
            case 1 -> totals.getImpbas1();
            case 2 -> totals.getImpbas2();
            case 3 -> totals.getImpbas3();
            case 4 -> totals.getImpbas4();
            default -> totals.getImpbas5();
        };
    }

    private static BigDecimal getImpiva(SalesNoteEntityTotals totals, int tramo) {
        return switch (tramo) {
            case 1 -> totals.getImpiva1();
            case 2 -> totals.getImpiva2();
            case 3 -> totals.getImpiva3();
            case 4 -> totals.getImpiva4();
            default -> totals.getImpiva5();
        };
    }

    // A legacy row written with nulls comes back without the group: the readers below tolerate
    // its absence and the caller applies the null to zero mapping.
    private static BigDecimal getTotdiv(SalesNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getTotdiv();
    }

    private static BigDecimal getImpirpfdiv(SalesNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getImpirpfdiv();
    }

    private static BigDecimal getIbirpfdiv(SalesNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getIbirpfdiv();
    }

    private static BigDecimal getImpbasDiv(SalesNoteEntityForeignCurrency foreignCurrency, int tramo) {
        if (foreignCurrency == null) {
            return null;
        }
        return switch (tramo) {
            case 1 -> foreignCurrency.getImpbas1div();
            case 2 -> foreignCurrency.getImpbas2div();
            case 3 -> foreignCurrency.getImpbas3div();
            case 4 -> foreignCurrency.getImpbas4div();
            default -> foreignCurrency.getImpbas5div();
        };
    }

    private static BigDecimal getImpivaDiv(SalesNoteEntityForeignCurrency foreignCurrency, int tramo) {
        if (foreignCurrency == null) {
            return null;
        }
        return switch (tramo) {
            case 1 -> foreignCurrency.getImpiva1div();
            case 2 -> foreignCurrency.getImpiva2div();
            case 3 -> foreignCurrency.getImpiva3div();
            case 4 -> foreignCurrency.getImpiva4div();
            default -> foreignCurrency.getImpiva5div();
        };
    }
}
