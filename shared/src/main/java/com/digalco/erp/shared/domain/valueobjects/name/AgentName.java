package com.digalco.erp.shared.domain.valueobjects.name;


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
