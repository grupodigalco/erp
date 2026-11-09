package com.digalco.erp.sales.note.application.dto;

import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditFieldLabel;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Diferencia detectada entre el albarán que Datom envió y el que el ERP Externo tiene.")
public record SalesNoteDiscrepancyDto(

        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000042")
        String documentKey,

        @Schema(description = "Ámbito de la discrepancia: cabecera o línea del albarán", example = "HEADER")
        AuditDiscrepancyScope scope,

        @Schema(description = "Número de línea cuando la discrepancia es de línea; nulo en cabecera",
                example = "3")
        Integer lineNumber,

        @Schema(description = "Vocabulario cerrado de discrepancias detectadas", example = "HEADER_FIELD_MISMATCH")
        AuditDiscrepancyCode code,

        @Schema(description = "Clave semántica de la columna comparada que difiere; nula cuando la ausencia del documento "
                + "es la discrepancia", example = "CUSTOMER_CODE")
        String field,

        @Schema(description = "Valor que Datom envió; nulo cuando la ausencia del documento es la discrepancia",
                example = "00001")
        String expectedValue,

        @Schema(description = "Valor que el ERP Externo tiene; nulo cuando la ausencia del documento es la discrepancia",
                example = "00002")
        String actualValue,

        @Schema(description = "Severidad de la discrepancia: ERROR o WARNING", example = "ERROR")
        AuditDiscrepancySeverity severity
) {

    // The HTTP contract of the sales module is its own: the shared discrepancy is translated into
    // it, so the shared engine never leaks into the transport of a module.
    public static SalesNoteDiscrepancyDto from(AuditDiscrepancy discrepancy) {
        return new SalesNoteDiscrepancyDto(
                discrepancy.documentKey(),
                discrepancy.scope(),
                discrepancy.lineNumber(),
                discrepancy.code(),
                AuditFieldLabel.of(discrepancy),
                discrepancy.expectedValue(),
                discrepancy.actualValue(),
                discrepancy.severity());
    }
}
