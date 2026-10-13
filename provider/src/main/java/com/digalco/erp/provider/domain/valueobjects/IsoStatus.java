package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;

import java.util.Locale;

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

    public static IsoStatus fromCode(String code) {
        if (code == null) {
            throw new InvalidIsoStatusException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        // Datom sends "" for providers with no ISO certification; NONE is the no-ISO sentinel.
        if (normalised.isEmpty()) {
            return NONE;
        }
        for (IsoStatus s : values()) {
            if (s.name().equals(normalised)) {
                return s;
            }
        }
        throw new InvalidIsoStatusException(code);
    }
}