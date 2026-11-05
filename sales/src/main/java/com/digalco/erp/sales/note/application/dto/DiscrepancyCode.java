package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Vocabulario cerrado de las discrepancias que la auditoría puede detectar.", enumAsRef = true)
public enum DiscrepancyCode {

    @Schema(description = "Datom envió el albarán y el ERP Externo no lo tiene")
    NOTE_MISSING_IN_ERP,

    @Schema(description = "El ERP Externo tiene el albarán dentro del rango auditado y Datom no lo envió")
    NOTE_UNEXPECTED_IN_ERP,

    @Schema(description = "Datom envió la línea y el ERP Externo no la tiene")
    LINE_MISSING_IN_ERP,

    @Schema(description = "El ERP Externo tiene la línea y Datom no la envió")
    LINE_UNEXPECTED_IN_ERP,

    @Schema(description = "Una columna de la cabecera del albarán tiene un valor distinto en el ERP Externo")
    HEADER_FIELD_MISMATCH,

    @Schema(description = "Una columna de una línea del albarán tiene un valor distinto en el ERP Externo")
    LINE_FIELD_MISMATCH
}
