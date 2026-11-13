package com.digalco.erp.shared.application.audit.http;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

// The HTTP shape of the audit of a range of documents, the same one for every module that
// audits a note. The dates travel in the canonical format of the REST boundary (dd-MM-yyyy).
@Schema(description = "Informe de la auditoría de consistencia por lotes.")
public record AuditBatchResultDto(

        @Schema(description = "Fecha de emisión inicial del rango auditado", example = "01-01-2026")
        LocalDate from,

        @Schema(description = "Fecha de emisión final del rango auditado", example = "31-01-2026")
        LocalDate to,

        @Schema(description = "Informe de cada documento enviado por Datom")
        List<AuditResultDto> results,

        @Schema(description = "Hallazgos de notas que el ERP Externo tiene dentro del rango y que Datom no envió; "
                + "cada elemento es un hallazgo (tipo, clave natural y severidad), no una discrepancia")
        List<AuditUnexpectedNoteDto> unexpectedInErp
) {
}
