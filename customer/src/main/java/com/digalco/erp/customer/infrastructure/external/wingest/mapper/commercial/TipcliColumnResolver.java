package com.digalco.erp.customer.infrastructure.external.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;

public final class TipcliColumnResolver {

    private TipcliColumnResolver() {
    }

    public static String resolve(CustomerTypeName customerType, CustomerIdentification id) {
        String typeValue = customerType != null ? customerType.value() : null;
        String regime = id.vatRegime() != null ? id.vatRegime().code() : null;

        if ("Distribución".equalsIgnoreCase(typeValue)) {
            boolean hasInvestmentRegime = "R1".equals(regime) || "R2".equals(regime);
            if (hasInvestmentRegime && id.taxInvestment()) {
                return "DIS2";
            }
            return "DIS";
        }

        if ("R2".equals(regime)) {
            return "EMPP";
        }

        Activity activity = id.activity();
        if (activity.hasActivity("COL"))          return "COL";
        if (activity.hasActivity("ORG"))          return "ORG";
        if (activity.hasActivity("EMPP"))         return "EMPP";
        if (activity.hasActivity("Particulares")) return "PAR";
        return "PAR";
    }
}