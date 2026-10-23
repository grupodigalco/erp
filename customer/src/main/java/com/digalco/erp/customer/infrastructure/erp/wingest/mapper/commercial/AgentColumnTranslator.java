package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;

public final class AgentColumnTranslator {

    private AgentColumnTranslator() {
    }

    public static int toColumn(AgentName agent) {
        return WingestAgentCode.of(agent).code();
    }
}
