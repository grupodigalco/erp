package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Referencias externas del albarán (las tres son opcionales).")
public record SalesNoteReferencesDto(

        @Schema(description = "Referencia de la orden de Datom (opcional)", example = "ORD-2026-9101")
        String orderReference,

        @Schema(description = "Referencia de la orden del cliente (opcional)", example = "CUST-9101")
        String customerOrderReference,

        @Schema(description = "Referencia del pedido web (opcional)", example = "WEB-9101")
        String webOrderReference
) {
}
