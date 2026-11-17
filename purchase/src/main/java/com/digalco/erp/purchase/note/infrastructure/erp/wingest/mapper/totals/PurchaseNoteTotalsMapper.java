package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.totals;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.VatRate;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityForeignCurrency;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityTaxConfiguration;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityTotals;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteVatTramos;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.currency.PurchaseNoteForeignCurrencyMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.tax.PurchaseNoteTaxConfigurationMapper;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyConversion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class PurchaseNoteTotalsMapper {

    private PurchaseNoteTotalsMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeTotals(entity, note);
    }

    // The totals are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeTotals(entity, note);
    }

    // The columns without the "div" suffix hold the amounts of the base currency, exactly like
    // the columns of the line (ADR-063 D8): the document amount divided by the exchange rate.
    private static void writeTotals(PurchaseNoteEntity entity, PurchaseNote note) {
        PurchaseNoteEntityTotals target = entity.getTotals();
        DocumentTotals totals = note.totals();
        if (totals == null) {
            return;
        }
        BigDecimal exchangeRate = note.currency() == null ? null : note.currency().exchangeRate().rate();

        target.setTotfac(toBaseCurrency(totals.total(), exchangeRate));
        // The domain does not transport a global discount amount.
        target.setImpdespro(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setTandespro(DecimalScales.zero(PurchaseNoteDefaults.WITHHOLDING_RATE_SCALE));

        BigDecimal[] bases = PurchaseNoteVatTramos.taxableBasesByTramo(totals.breakdown());
        BigDecimal[] taxes = PurchaseNoteVatTramos.taxAmountsByTramo(totals.breakdown());
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            setImpbas(target, tramo, toBaseCurrency(bases[tramo - 1], exchangeRate));
            setImpiva(target, tramo, toBaseCurrency(taxes[tramo - 1], exchangeRate));
            // The domain does not model the equivalence surcharge: it is written as zero.
            setImprec(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        }

        Withholding withholding = note.taxConfiguration() == null ? null : note.taxConfiguration().withholding();
        target.setTanirpf(withholding == null || withholding.rate() == null || withholding.rate().value() == null
                ? DecimalScales.zero(PurchaseNoteDefaults.WITHHOLDING_RATE_SCALE)
                : DecimalScales.scale(withholding.rate().value(),
                        PurchaseNoteDefaults.WITHHOLDING_RATE_SCALE));
        target.setImpbasirpf(withholding == null || withholding.base() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : toBaseCurrency(withholding.base().value(), exchangeRate));
        target.setImpirpf(withholding == null || withholding.amount() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : toBaseCurrency(withholding.amount().value(), exchangeRate));
    }

    public static DocumentTotals toDomain(PurchaseNoteEntityTotals totals,
                                          PurchaseNoteEntityForeignCurrency foreignCurrency,
                                          PurchaseNoteEntityTaxConfiguration taxConfiguration,
                                          Currency currency,
                                          Withholding withholding) {
        List<VatBreakdownLine> breakdown = new ArrayList<>();
        BigDecimal taxableBase = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            BigDecimal base = scaledAmount(PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
                    getImpbas(totals, tramo), getImpbasDiv(foreignCurrency, tramo)));
            BigDecimal tax = scaledAmount(PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
                    getImpiva(totals, tramo), getImpivaDiv(foreignCurrency, tramo)));
            taxableBase = taxableBase.add(base);
            taxAmount = taxAmount.add(tax);
            if (base.signum() == 0 && tax.signum() == 0) {
                continue;
            }
            ProductVatType vatType = PurchaseNoteVatTramos.typeOf(tramo);
            BigDecimal rate = PurchaseNoteTaxConfigurationMapper.toDomainTaxPercentage(taxConfiguration, tramo);
            breakdown.add(new VatBreakdownLine(vatType,
                    new VatRate(rate == null ? BigDecimal.ZERO : rate.setScale(2, RoundingMode.HALF_UP)),
                    amount(base, currency),
                    amount(tax, currency),
                    amount(base.add(tax), currency)));
        }
        BigDecimal total = scaledAmount(PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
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

    // A note without withholding has no rate in the row, so the absence is the honest reading.
    public static Withholding toDomainWithholding(PurchaseNoteEntityTotals totals,
                                                   PurchaseNoteEntityForeignCurrency foreignCurrency,
                                                   Currency currency) {
        BigDecimal rate = totals.getTanirpf();
        if (rate == null || rate.signum() == 0) {
            return null;
        }
        BigDecimal base = scaledAmount(PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
                totals.getImpbasirpf(), getIbirpfdiv(foreignCurrency)));
        BigDecimal amount = scaledAmount(PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
                totals.getImpirpf(), getImpirpfdiv(foreignCurrency)));
        return new Withholding(
                // ADR-007 bypass: the rate comes from an already persisted row, so a legacy value
                // outside 0..100 is rehydrated verbatim — the read path never throws.
                new WithholdingRate(rate.setScale(2, RoundingMode.HALF_UP)),
                base == null ? null : amount(base, currency),
                amount == null ? null : amount(amount, currency));
    }

    private static BigDecimal toBaseCurrency(Amount documentAmount, BigDecimal exchangeRate) {
        if (documentAmount == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return toBaseCurrency(documentAmount.value(), exchangeRate);
    }

    private static BigDecimal toBaseCurrency(BigDecimal documentAmount, BigDecimal exchangeRate) {
        if (documentAmount == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return CurrencyConversion.toBaseCurrency(documentAmount, exchangeRate, DecimalScales.COLUMN_SCALE);
    }

    private static BigDecimal scaledAmount(BigDecimal columnValue) {
        if (columnValue == null) {
            return BigDecimal.ZERO;
        }
        return columnValue.setScale(2, RoundingMode.HALF_UP);
    }

    // ADR-007 bypass: the amounts come from already persisted rows, so a legacy negative value
    // is rehydrated verbatim — the read path never throws.
    private static Amount amount(BigDecimal value, Currency currency) {
        return new Amount(value.setScale(2, RoundingMode.HALF_UP), currency);
    }

    private static void setImpbas(PurchaseNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpbas1(value);
            case 2 -> target.setImpbas2(value);
            case 3 -> target.setImpbas3(value);
            case 4 -> target.setImpbas4(value);
            default -> target.setImpbas5(value);
        }
    }

    private static void setImpiva(PurchaseNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpiva1(value);
            case 2 -> target.setImpiva2(value);
            case 3 -> target.setImpiva3(value);
            case 4 -> target.setImpiva4(value);
            default -> target.setImpiva5(value);
        }
    }

    private static void setImprec(PurchaseNoteEntityTotals target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImprec1(value);
            case 2 -> target.setImprec2(value);
            case 3 -> target.setImprec3(value);
            case 4 -> target.setImprec4(value);
            default -> target.setImprec5(value);
        }
    }

    private static BigDecimal getImpbas(PurchaseNoteEntityTotals totals, int tramo) {
        return switch (tramo) {
            case 1 -> totals.getImpbas1();
            case 2 -> totals.getImpbas2();
            case 3 -> totals.getImpbas3();
            case 4 -> totals.getImpbas4();
            default -> totals.getImpbas5();
        };
    }

    private static BigDecimal getImpiva(PurchaseNoteEntityTotals totals, int tramo) {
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
    private static BigDecimal getTotdiv(PurchaseNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getTotdiv();
    }

    private static BigDecimal getImpirpfdiv(PurchaseNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getImpirpfdiv();
    }

    private static BigDecimal getIbirpfdiv(PurchaseNoteEntityForeignCurrency foreignCurrency) {
        return foreignCurrency == null ? null : foreignCurrency.getIbirpfdiv();
    }

    private static BigDecimal getImpbasDiv(PurchaseNoteEntityForeignCurrency foreignCurrency, int tramo) {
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

    private static BigDecimal getImpivaDiv(PurchaseNoteEntityForeignCurrency foreignCurrency, int tramo) {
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
