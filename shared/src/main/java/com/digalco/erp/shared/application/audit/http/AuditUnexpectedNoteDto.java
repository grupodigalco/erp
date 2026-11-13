package com.digalco.erp.shared.application.audit.http;

import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import io.swagger.v3.oas.annotations.media.Schema;

// The finding of the notes the external ERP holds inside the audited range and that Datom did
// not send. It is not a discrepancy: no column is compared, so the element carries only what
// the finding really knows, and no physical column of the external ERP.
@Schema(description = "Documento que el ERP Externo tiene dentro del rango auditado y que Datom no envió.")
public record AuditUnexpectedNoteDto(

        @Schema(description = "Tipo de discrepancia del hallazgo", example = "NOTE_UNEXPECTED_IN_ERP")
        AuditDiscrepancyCode type,

        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000042")
        String documentKey,

        @Schema(description = "Severidad de la discrepancia: ERROR o WARNING", example = "WARNING")
        AuditDiscrepancySeverity severity
) {

    public static AuditUnexpectedNoteDto unexpectedInErp(String documentKey) {
        return new AuditUnexpectedNoteDto(
                AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                documentKey,
                AuditDiscrepancySeverity.WARNING);
    }
}
