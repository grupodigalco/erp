package com.digalco.erp.purchase.application.dto;

import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditFieldLabel;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Diferencia detectada entre el albarán de compra que Datom envió y el que el ERP Externo tiene.")
public record Discrepancy(
        @Schema(description = "Ámbito de la discrepancia: cabecera o línea del albarán", example = "HEADER")
        AuditDiscrepancyScope scope,
        @Schema(description = "Número de línea cuando la discrepancia es de línea; nulo en cabecera", example = "3")
        Integer lineNumber,
        @Schema(description = "Vocabulario cerrado de discrepancias detectadas", example = "HEADER_FIELD_MISMATCH")
        AuditDiscrepancyCode type,
        @Schema(description = "Clave semántica de la columna comparada que difiere; nula cuando la ausencia del documento "
                + "es la discrepancia", example = "TOTAL_AMOUNT")
        String field,
        @Schema(description = "Valor que Datom envió; nulo cuando la ausencia del documento es la discrepancia",
                example = "60.500000")
        String expectedValue,
        @Schema(description = "Valor que el ERP Externo tiene; nulo cuando la ausencia del documento es la discrepancia",
                example = "61.500000")
        String actualValue,
        @Schema(description = "Severidad de la discrepancia: ERROR o WARNING", example = "ERROR")
        AuditDiscrepancySeverity severity) {

    // The shared discrepancy is translated into the contract of the purchase module, so the
    // shared engine never leaks into the transport of the module.
    public static Discrepancy from(AuditDiscrepancy discrepancy) {
        return new Discrepancy(
                discrepancy.scope(),
                discrepancy.lineNumber(),
                discrepancy.code(),
                AuditFieldLabel.of(discrepancy),
                discrepancy.expectedValue(),
                discrepancy.actualValue(),
                discrepancy.severity());
    }
}
