package com.digalco.erp.purchase.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Informe de la auditoría de consistencia de un lote de albaranes de compra.")
public record PurchaseNoteBatchAuditReport(
        @Schema(description = "Fecha de emisión inicial del rango auditado, inclusiva", example = "01-03-2026")
        LocalDate startDate,
        @Schema(description = "Fecha de emisión final del rango auditado, inclusiva", example = "31-03-2026")
        LocalDate endDate,
        @Schema(description = "Informe de cada albarán enviado por Datom")
        List<PurchaseNoteAuditReport> reports,
        @Schema(description = "Albaranes que el ERP Externo tiene dentro del rango y que Datom no envió")
        List<UnexpectedPurchaseNote> unexpectedInErp) {
}
