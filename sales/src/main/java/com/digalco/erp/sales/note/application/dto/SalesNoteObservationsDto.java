package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Observaciones del documento (ambas opcionales).")
public record SalesNoteObservationsDto(

        @Schema(description = "Observaciones impresas para el cliente (opcional)",
                example = "Observación visible para el cliente")
        String publicObservations,

        @Schema(description = "Observaciones de uso interno (opcional)", example = "Observación interna")
        String internalObservations
) {
}
