package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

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

    private static final Map<Integer, WingestAgentCode> BY_CODE = Map.of(
            NONE.code(), NONE,
            DIGALCO.code(), DIGALCO,
            ZOCA.code(), ZOCA,
            DIGAMAC.code(), DIGAMAC,
            PROST.code(), PROST);

    private final int code;

    WingestAgentCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    // NONE means "no agent", so it has no canonical name.
    public String agentName() {
        return this == NONE ? null : name();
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

    public static Optional<WingestAgentCode> ofCode(Integer code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_CODE.get(code));
    }
}
