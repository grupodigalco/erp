package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.tax;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentVatRates;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.VatExemption;
import com.digalco.erp.purchase.note.domain.model.vo.VatRate;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityTaxConfiguration;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteVatTramos;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.money.ExchangeRate;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatRegimeColumnTranslator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PurchaseNoteTaxConfigurationMapper {

    private PurchaseNoteTaxConfigurationMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeTaxConfiguration(entity, note);
    }

    // The tax configuration is pure content of the document, so an update writes it exactly like
    // a creation does.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeTaxConfiguration(entity, note);
    }

    private static void writeTaxConfiguration(PurchaseNoteEntity entity, PurchaseNote note) {
        PurchaseNoteEntityTaxConfiguration target = entity.getTaxConfiguration();
        TaxConfiguration configuration = note.taxConfiguration();
        target.setRegiva(configuration == null ? ""
                : VatRegimeColumnTranslator.toRegivaColumn(configuration.vatRegime()));
        target.setTipiva(configuration == null ? ""
                : VatRegimeColumnTranslator.toVatTypeColumn(configuration.vatRegime()));
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            ProductVatType vatType = PurchaseNoteVatTramos.typeOf(tramo);
            VatRate rate = configuration == null ? null : configuration.rateFor(vatType);
            setTpciva(target, tramo, rate == null ? null : rate.value());
            // The domain does not model the equivalence surcharge: it is written as zero instead
            // of an invented amount.
            setTpcrec(target, tramo, DecimalScales.zero(PurchaseNoteDefaults.TAX_RATE_SCALE));
        }
        // The exemption is a property of the document, not of a category: no tramo has an exempt
        // base.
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
                : DecimalScales.scale(currency.exchangeRate().rate(),
                        PurchaseNoteDefaults.EXCHANGE_RATE_SCALE));
    }

    public static TaxConfiguration toDomain(PurchaseNoteEntityTaxConfiguration configuration,
                                             Withholding withholding) {
        Map<ProductVatType, VatRate> rates = new LinkedHashMap<>();
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            ProductVatType vatType = PurchaseNoteVatTramos.typeOf(tramo);
            BigDecimal rate = toDomainTaxPercentage(configuration, tramo);
            if (rate == null || rate.signum() == 0) {
                continue;
            }
            rates.put(vatType, new VatRate(rate.setScale(2, RoundingMode.HALF_UP)));
        }
        return new TaxConfiguration(
                VatRegimeColumnTranslator.toDomain(configuration.getRegiva()),
                // The header does not store the exemption: absence is the documented default.
                VatExemption.NONE,
                DocumentVatRates.create(rates),
                withholding);
    }

    public static DocumentCurrency toDomainCurrency(PurchaseNoteEntity entity) {
        PurchaseNoteEntityTaxConfiguration configuration = entity.getTaxConfiguration();
        Currency currency = CurrencyColumnCodes.currencyOf(configuration.getCoddiv());
        BigDecimal rate = configuration.getUltval();
        ExchangeRate exchangeRate = rate == null || rate.signum() <= 0
                ? ExchangeRate.ONE
                : ExchangeRate.create(rate);
        return new DocumentCurrency(currency, exchangeRate);
    }

    private static void setTpciva(PurchaseNoteEntityTaxConfiguration target, int tramo, BigDecimal value) {
        BigDecimal rate = DecimalScales.scale(value, PurchaseNoteDefaults.TAX_RATE_SCALE);
        if (rate == null) {
            rate = DecimalScales.zero(PurchaseNoteDefaults.TAX_RATE_SCALE);
        }
        switch (tramo) {
            case 1 -> target.setTpciva1(rate);
            case 2 -> target.setTpciva2(rate);
            case 3 -> target.setTpciva3(rate);
            case 4 -> target.setTpciva4(rate);
            default -> target.setTpciva5(rate);
        }
    }

    private static void setTpcrec(PurchaseNoteEntityTaxConfiguration target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setTpcrec1(value);
            case 2 -> target.setTpcrec2(value);
            case 3 -> target.setTpcrec3(value);
            case 4 -> target.setTpcrec4(value);
            default -> target.setTpcrec5(value);
        }
    }

    public static BigDecimal toDomainTaxPercentage(PurchaseNoteEntityTaxConfiguration configuration, int tramo) {
        if (configuration == null) {
            return null;
        }
        return switch (tramo) {
            case 1 -> configuration.getTpciva1();
            case 2 -> configuration.getTpciva2();
            case 3 -> configuration.getTpciva3();
            case 4 -> configuration.getTpciva4();
            default -> configuration.getTpciva5();
        };
    }
}
