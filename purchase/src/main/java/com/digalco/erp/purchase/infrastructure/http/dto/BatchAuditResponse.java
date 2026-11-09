package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.dto.PurchaseNoteBatchAuditReport;
import com.digalco.erp.purchase.application.dto.UnexpectedPurchaseNote;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Informe de la auditoría de consistencia de un lote de albaranes de compra")
public record BatchAuditResponse(
        @Schema(description = "Fecha de emisión inicial del rango auditado, inclusiva", example = "2026-03-01")
        LocalDate startDate,
        @Schema(description = "Fecha de emisión final del rango auditado, inclusiva", example = "2026-03-31")
        LocalDate endDate,
        @Schema(description = "Informe de cada albarán enviado por Datom")
        List<PurchaseNoteAuditReport> reports,
        @Schema(description = "Albaranes que el ERP Externo tiene dentro del rango y que Datom no envió")
        List<UnexpectedPurchaseNote> unexpectedInErp) {

    public static BatchAuditResponse from(PurchaseNoteBatchAuditReport report) {
        return new BatchAuditResponse(
                report.startDate(),
                report.endDate(),
                report.reports(),
                report.unexpectedInErp());
    }
}
