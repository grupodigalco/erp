package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Informe de la auditoría de consistencia por lotes.")
public record SalesNoteAuditBatchResultDto(

        @Schema(description = "Fecha de emisión inicial del rango auditado", example = "01-01-2026")
        LocalDate from,

        @Schema(description = "Fecha de emisión final del rango auditado", example = "31-01-2026")
        LocalDate to,

        @Schema(description = "Informe de cada albarán enviado por Datom")
        List<SalesNoteAuditResultDto> results,

        @Schema(description = "Hallazgos de notas que el ERP Externo tiene dentro del rango y que Datom no envió; "
                + "cada elemento es un hallazgo (tipo, clave natural y severidad), no una discrepancia")
        List<UnexpectedSalesNote> unexpectedInErp
) {
}
