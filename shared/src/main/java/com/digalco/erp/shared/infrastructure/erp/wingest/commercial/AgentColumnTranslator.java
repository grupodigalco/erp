package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;

import java.util.Optional;

public final class AgentColumnTranslator {

    private AgentColumnTranslator() {
    }

    public static int toColumn(AgentName agent) {
        return WingestAgentCode.of(agent).code();
    }

    // Absence is never an exception nor an empty value object: an absent, NONE or unknown
    // code simply means that the note carries no commercial agent.
    public static Optional<AgentName> toDomain(Integer codrep) {
        return WingestAgentCode.ofCode(codrep)
                .filter(code -> code != WingestAgentCode.NONE)
                .map(WingestAgentCode::agentName)
                .map(AgentName::create);
    }
}
