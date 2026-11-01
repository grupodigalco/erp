package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteVatTramos;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.ExchangeRate;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SalesNoteTaxConfigurationMapper {

    private SalesNoteTaxConfigurationMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        writeTaxConfiguration(entity, note);
    }

    // The tax configuration is pure content of the document, so an update writes it exactly like
    // a creation does.
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        writeTaxConfiguration(entity, note);
    }

    private static void writeTaxConfiguration(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityTaxConfiguration target = entity.getTaxConfiguration();
        TaxConfiguration configuration = note.taxConfiguration();
        target.setRegiva(configuration.vatRegime() == null ? "" : configuration.vatRegime().code());
        target.setIvaobs("");
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            ProductVatType vatType = SalesNoteVatTramos.typeOf(tramo);
            VatRate rate = configuration.rateFor(vatType);
            setTpciva(target, tramo, rate == null ? null : rate.value());
            // The domain does not model the equivalence surcharge: it is written as zero instead
            // of an invented amount (D4).
            setTpcrec(target, tramo, SalesNoteDefaults.zero(SalesNoteDefaults.TAX_RATE_SCALE));
        }
        // The exemption is a property of the document, not of a category: no tramo has an exempt
        // base (D5).
        target.setEsimpbas1(false);
        target.setEsimpbas2(false);
        target.setEsimpbas3(false);
        target.setEsimpbas4(false);

        DocumentCurrency currency = note.currency();
        target.setCoddiv(currency == null
                ? CurrencyColumnCodes.EMPTY_SENTINEL
                : CurrencyColumnCodes.codeOf(currency.currency()));
        target.setUltval(currency == null
                ? BigDecimal.ONE
                : SalesNoteDefaults.scale(currency.exchangeRate().rate(),
                        SalesNoteDefaults.EXCHANGE_RATE_SCALE));
    }

    public static TaxConfiguration toDomain(SalesNoteEntityTaxConfiguration configuration,
                                             Withholding withholding) {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            ProductVatType vatType = SalesNoteVatTramos.typeOf(tramo);
            BigDecimal rate = getTpciva(configuration, tramo);
            if (rate == null || rate.signum() == 0) {
                continue;
            }
            rates.put(vatType, new VatRate(rate.setScale(2, RoundingMode.HALF_UP)));
        }
        return new TaxConfiguration(
                toDomainVatRegime(configuration.getRegiva()),
                // The header does not store the exemption: absence is the documented default.
                VatExemption.NONE,
                new DocumentVatRates(rates),
                withholding);
    }

    public static DocumentCurrency toDomainCurrency(SalesNoteEntity entity) {
        SalesNoteEntityTaxConfiguration configuration = entity.getTaxConfiguration();
        Currency currency = CurrencyColumnCodes.currencyOf(configuration.getCoddiv());
        BigDecimal rate = configuration.getUltval();
        ExchangeRate exchangeRate = rate == null || rate.signum() <= 0
                ? ExchangeRate.ONE
                : ExchangeRate.create(rate);
        return new DocumentCurrency(currency, exchangeRate);
    }

    private static VatRegime toDomainVatRegime(String regiva) {
        String regime = MappingUtils.nullIfBlank(regiva);
        return regime == null ? null : VatRegime.of(regime);
    }

    private static void setTpciva(SalesNoteEntityTaxConfiguration target, int tramo, BigDecimal value) {
        BigDecimal rate = SalesNoteDefaults.scale(value, SalesNoteDefaults.TAX_RATE_SCALE);
        if (rate == null) {
            rate = SalesNoteDefaults.zero(SalesNoteDefaults.TAX_RATE_SCALE);
        }
        switch (tramo) {
            case 1 -> target.setTpciva1(rate);
            case 2 -> target.setTpciva2(rate);
            case 3 -> target.setTpciva3(rate);
            case 4 -> target.setTpciva4(rate);
            default -> target.setTpciva5(rate);
        }
    }

    private static void setTpcrec(SalesNoteEntityTaxConfiguration target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setTpcrec1(value);
            case 2 -> target.setTpcrec2(value);
            case 3 -> target.setTpcrec3(value);
            case 4 -> target.setTpcrec4(value);
            default -> target.setTpcrec5(value);
        }
    }

    public static BigDecimal getTpciva(SalesNoteEntityTaxConfiguration configuration, int tramo) {
        return switch (tramo) {
            case 1 -> configuration.getTpciva1();
            case 2 -> configuration.getTpciva2();
            case 3 -> configuration.getTpciva3();
            case 4 -> configuration.getTpciva4();
            default -> configuration.getTpciva5();
        };
    }
}
