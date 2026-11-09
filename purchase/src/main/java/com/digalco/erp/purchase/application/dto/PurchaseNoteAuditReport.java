package com.digalco.erp.purchase.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Informe de la auditoría de consistencia de un albarán de compra.")
public record PurchaseNoteAuditReport(
        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000100")
        String documentKey,
        @Schema(description = "Discrepancias detectadas entre el albarán de Datom y el que el ERP Externo tiene")
        List<Discrepancy> discrepancies) {
}
