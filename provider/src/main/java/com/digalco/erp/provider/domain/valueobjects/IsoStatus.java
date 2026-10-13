package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;

import java.util.Locale;

public enum IsoStatus {
    SIN_ISO(""),
    APROBADO_CERTIFICADO("Aprovado por certificado/ISO"),
    APROBADO_HISTORICO("Aprobado por Histórico"),
    APROBADO_PERIODO_PRUEBA("Aprovado por período de prueba"),
    APROBADO_SUSPENSO("Aprobado por suspenso"),
    SUSPENSO("Suspenso");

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
        // Datom sends "" for providers with no ISO certification; SIN_ISO is the no-ISO sentinel.
        if (normalised.isEmpty()) {
            return SIN_ISO;
        }
        for (IsoStatus s : values()) {
            if (s.name().equals(normalised)) {
                return s;
            }
        }
        throw new InvalidIsoStatusException(code);
    }
}