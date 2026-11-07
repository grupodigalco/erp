package com.digalco.erp.purchase.infrastructure.http.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Identidad del albarán de compra sincronizado en el ERP Externo")
public record SyncPurchaseNoteResponse(

        @Schema(description = "Ejercicio fiscal del albarán de compra sincronizado", example = "2026")
        int exercise,

        @Schema(description = "Número del albarán de compra sincronizado", example = "42")
        int number
) {
}
