package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Informe de la auditoría de consistencia de un albarán de venta.")
public record SalesNoteAuditResultDto(

        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000042")
        String documentKey,

        @Schema(description = "Discrepancias detectadas en el albarán; una lista vacía significa que el albarán es consistente")
        List<SalesNoteDiscrepancyDto> discrepancies
) {
}
