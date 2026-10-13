package com.digalco.erp.provider.domain.valueobjects;

public enum IsoStatus {
    NONE(""),
    CERTIFICATE_APPROVED("Aprovado por certificado/ISO"),
    HISTORY_APPROVED("Aprobado por Histórico"),
    TRIAL_APPROVED("Aprovado por período de prueba"),
    REJECTED_APPROVED("Aprobado por suspenso"),
    REJECTED("Suspenso");

    private final String description;

    IsoStatus(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}