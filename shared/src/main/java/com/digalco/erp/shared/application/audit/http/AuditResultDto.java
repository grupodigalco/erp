package com.digalco.erp.shared.application.audit.http;

import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

// The HTTP shape of the audit of one document, the same one for every module that audits a
// note. A document absent in the external ERP is a report with a NOTE_MISSING_IN_ERP
// discrepancy, not an error.
@Schema(description = "Informe de la auditoría de consistencia de un documento.")
public record AuditResultDto(

        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000042")
        String documentKey,

        @Schema(description = "Discrepancias detectadas en el documento; una lista vacía significa que el documento "
                + "es consistente")
        List<AuditDiscrepancyDto> discrepancies
) {

    public static AuditResultDto from(String documentKey, List<AuditDiscrepancy> discrepancies) {
        return new AuditResultDto(documentKey, discrepancies.stream().map(AuditDiscrepancyDto::from).toList());
    }

    // The absence of the document in the external ERP is built here, so every module reports it
    // with the very same vocabulary.
    public static AuditResultDto missingInErp(String documentKey) {
        AuditDiscrepancy missing = new AuditDiscrepancy(
                documentKey,
                AuditDiscrepancyScope.HEADER,
                null,
                AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                null,
                null,
                null,
                AuditDiscrepancySeverity.ERROR);
        return new AuditResultDto(documentKey, List.of(AuditDiscrepancyDto.from(missing)));
    }
}
