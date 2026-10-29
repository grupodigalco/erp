package com.digalco.erp.sales.note.application.usecase;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Resultado de la sincronización de un albarán de venta con el ERP Externo.")
public record SalesNoteSyncResult(

        @Schema(description = "Ejercicio fiscal del albarán sincronizado", example = "2026")
        int exercise,

        @Schema(description = "Serie de facturación del albarán sincronizado", example = "1")
        int series,

        @Schema(description = "Número del albarán sincronizado", example = "42")
        int number,

        @Schema(description = "Momento de la sincronización", example = "2026-01-10T10:15:30Z")
        Instant timestamp,

        @Schema(description = "Acción ejecutada en el ERP Externo: CREATED o UPDATED", example = "CREATED")
        Action action
) {

    public enum Action {
        CREATED,
        UPDATED
    }
}
