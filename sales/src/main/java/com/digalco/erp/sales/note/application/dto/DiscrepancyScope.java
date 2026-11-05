package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Ámbito de una discrepancia de la auditoría de consistencia: HEADER para la cabecera del albarán, LINE para una de sus líneas.", enumAsRef = true)
public enum DiscrepancyScope {

    HEADER,
    LINE
}
