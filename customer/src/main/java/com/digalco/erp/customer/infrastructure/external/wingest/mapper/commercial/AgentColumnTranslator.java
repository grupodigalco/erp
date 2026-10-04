package com.digalco.erp.customer.infrastructure.external.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.AgentName;

import java.util.Locale;

public final class AgentColumnTranslator {

    private static final int DEFAULT_CODREP = 4;

    private AgentColumnTranslator() {
    }

    public static int toColumn(AgentName agent) {
        if (agent == null) {
            return DEFAULT_CODREP;
        }
        String normalized = agent.value().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "digalco" -> 102;
            case "zoca"    -> 111;
            case "digamac" -> 107;
            case "prost"   -> 103;
            default        -> DEFAULT_CODREP;
        };
    }
}