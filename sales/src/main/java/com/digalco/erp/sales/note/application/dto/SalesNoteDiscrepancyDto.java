package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Diferencia detectada entre el albarán que Datom envió y el que el ERP Externo tiene.")
public record SalesNoteDiscrepancyDto(

        @Schema(description = "Clave natural del documento auditado: ejercicio y número", example = "26/000042")
        String documentKey,

        @Schema(description = "Ámbito de la discrepancia: cabecera o línea del albarán", example = "HEADER")
        DiscrepancyScope scope,

        @Schema(description = "Número de línea cuando la discrepancia es de línea; nulo en cabecera",
                example = "3")
        Integer lineNumber,

        @Schema(description = "Vocabulario cerrado de discrepancias detectadas", example = "HEADER_FIELD_MISMATCH")
        DiscrepancyCode code,

        @Schema(description = "Columna comparada que difiere; nula cuando la ausencia del documento es la discrepancia",
                example = "CODCLI")
        String field,

        @Schema(description = "Valor que Datom envió; nulo cuando la ausencia del documento es la discrepancia",
                example = "00001")
        String expectedValue,

        @Schema(description = "Valor que el ERP Externo tiene; nulo cuando la ausencia del documento es la discrepancia",
                example = "00002")
        String actualValue,

        @Schema(description = "Severidad de la discrepancia: ERROR o WARNING", example = "ERROR")
        DiscrepancySeverity severity
) {
}
