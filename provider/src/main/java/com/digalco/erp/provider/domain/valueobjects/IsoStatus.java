package com.digalco.erp.provider.domain.valueobjects;

public enum IsoStatus {
    NONE(""),
    CERTIFICATE_APPROVED("Approved by certificate/ISO"),
    HISTORY_APPROVED("Approved by history"),
    TRIAL_APPROVED("Approved by trial period"),
    REJECTED_APPROVED("Approved after rejection"),
    REJECTED("Suspended");

    private final String description;

    IsoStatus(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}