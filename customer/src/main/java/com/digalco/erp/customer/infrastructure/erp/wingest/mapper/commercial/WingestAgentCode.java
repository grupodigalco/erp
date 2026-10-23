package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;

import java.util.Locale;
import java.util.Map;

// Single source of truth for the Wingest CODREP column: the agent catalogue
// and the default agent code (NONE).
public enum WingestAgentCode {

    NONE(4),
    DIGALCO(102),
    ZOCA(111),
    DIGAMAC(107),
    PROST(103);

    private static final Map<String, WingestAgentCode> CATALOGUE = Map.of(
            "digalco", DIGALCO,
            "zoca", ZOCA,
            "digamac", DIGAMAC,
            "prost", PROST);

    private final int code;

    WingestAgentCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static WingestAgentCode of(AgentName agent) {
        if (agent == null) {
            return NONE;
        }
        String raw = agent.value();
        if (raw == null) {
            return NONE;
        }
        return CATALOGUE.getOrDefault(raw.toLowerCase(Locale.ROOT), NONE);
    }
}
