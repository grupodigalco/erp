package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record AgentName(String value) {

    public static AgentName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("agent");
        }
        return new AgentName(value);
    }
}
