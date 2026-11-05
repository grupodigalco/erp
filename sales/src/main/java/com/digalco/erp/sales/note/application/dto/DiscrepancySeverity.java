package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Severidad de una discrepancia de la auditoría de consistencia: ERROR para una contradicción del ERP Externo, WARNING para una diferencia esperable.", enumAsRef = true)
public enum DiscrepancySeverity {

    ERROR,
    WARNING
}
