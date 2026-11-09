package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;

import java.util.Set;

public final class TipcliColumnResolver {

    private static final String TIPCLI_COL = "COL";
    private static final String TIPCLI_ORG = "ORG";
    private static final String TIPCLI_EMPP = "EMPP";
    private static final String TIPCLI_PAR = "PAR";
    private static final String TIPCLI_DIS = "DIS";
    private static final String TIPCLI_DIS2 = "DIS2";

    private static final String ACTIVITY_COL = "COL";
    private static final String ACTIVITY_ORG = "ORG";
    private static final String ACTIVITY_EMPP = "EMPP";
    private static final String ACTIVITY_INDIVIDUALS = "Particulares";
    private static final String ACTIVITY_DISTRIBUTION = "Distribución";

    private static final Activity FALLBACK_ACTIVITY = Activity.create(Set.of(ACTIVITY_INDIVIDUALS));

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

    public static Activity resolveActivity(String tipcli) {
        if (tipcli == null) {
            return FALLBACK_ACTIVITY;
        }
        String normalized = tipcli.trim();
        if (normalized.isEmpty()) {
            return FALLBACK_ACTIVITY;
        }
        return switch (normalized.toUpperCase()) {
            case TIPCLI_COL  -> Activity.create(Set.of(ACTIVITY_COL));
            case TIPCLI_ORG  -> Activity.create(Set.of(ACTIVITY_ORG));
            case TIPCLI_EMPP -> Activity.create(Set.of(ACTIVITY_EMPP));
            case TIPCLI_PAR  -> Activity.create(Set.of(ACTIVITY_INDIVIDUALS));
            case TIPCLI_DIS, TIPCLI_DIS2 -> Activity.create(Set.of(ACTIVITY_DISTRIBUTION));
            default -> FALLBACK_ACTIVITY;
        };
    }
}
