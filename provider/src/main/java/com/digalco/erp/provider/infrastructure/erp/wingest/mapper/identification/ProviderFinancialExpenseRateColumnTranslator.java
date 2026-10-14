package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;

import java.math.BigDecimal;

public final class ProviderFinancialExpenseRateColumnTranslator {

    private static final BigDecimal MAX = new BigDecimal("100.00");

    private ProviderFinancialExpenseRateColumnTranslator() {
    }

    public static BigDecimal toColumn(FinancialExpenseRate financialExpenseRate) {
        if (financialExpenseRate == null) {
            return null;
        }
        return financialExpenseRate.value();
    }

    public static FinancialExpenseRate toDomain(BigDecimal tangasfin) {
        if (tangasfin == null || tangasfin.signum() == 0) {
            return null;
        }
        if (tangasfin.signum() < 0 || tangasfin.compareTo(MAX) > 0) {
            return null;
        }
        return new FinancialExpenseRate(tangasfin);
    }
}
