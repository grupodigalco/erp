package com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;

import java.math.BigDecimal;

public final class WithholdingRateColumnTranslator {

    private static final int WITHHOLDING_MAX = 100;

    public static WithholdingRate toDomain(BigDecimal tanirpf) {
        if (tanirpf == null || tanirpf.signum() == 0) {
            return null;
        }
        if (tanirpf.signum() < 0 || tanirpf.compareTo(BigDecimal.valueOf(WITHHOLDING_MAX)) > 0) {
            return null;
        }
        return new WithholdingRate(tanirpf);
    }

    private WithholdingRateColumnTranslator() {
    }
}