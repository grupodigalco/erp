package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

// The single owner of the currency conversion of the note (D8). The columns without the "div"
// suffix hold the amounts of the base currency (EUR) and the columns with the "div" suffix hold
// the same amounts expressed in the currency of the document. Both the header and the line use
// this class, so neither group depends on the other.
public final class SalesNoteCurrencyConversion {

    private SalesNoteCurrencyConversion() {
    }

    // The base amount is the document amount divided by the exchange rate.
    public static BigDecimal toBaseCurrency(BigDecimal documentAmount, BigDecimal exchangeRate, int scale) {
        if (documentAmount == null) {
            return null;
        }
        if (exchangeRate == null || exchangeRate.signum() == 0) {
            return DecimalScales.scale(documentAmount, scale);
        }
        return documentAmount.divide(exchangeRate, scale, RoundingMode.HALF_UP);
    }

    // The document amount is the base amount multiplied by the exchange rate. It is the inverse of
    // the conversion above and it is what the read path needs to rebuild an amount of the document
    // currency from a column that stores the base currency.
    public static BigDecimal toDocumentCurrency(BigDecimal baseAmount, BigDecimal exchangeRate, int scale) {
        if (baseAmount == null) {
            return null;
        }
        if (exchangeRate == null || exchangeRate.signum() == 0) {
            return DecimalScales.scale(baseAmount, scale);
        }
        return baseAmount.multiply(exchangeRate).setScale(scale, RoundingMode.HALF_UP);
    }
}
