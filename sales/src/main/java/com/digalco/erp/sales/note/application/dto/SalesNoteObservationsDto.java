package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Observaciones del documento (ambas opcionales).")
public record SalesNoteObservationsDto(

        @Schema(description = "Observaciones impresas para el cliente (opcional)",
                example = "Albarán con líneas independientes, sin jerarquía")
        String publicObservations,

        @Schema(description = "Observaciones de uso interno (opcional)", example = "A · STANDALONE")
        String internalObservations
) {
}
