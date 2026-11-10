package com.digalco.erp.purchase.application.dto;

import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

// The finding of the notes the external ERP holds inside the audited window and that Datom did
// not send. The physical column names are the ones of the audit contract, so the consumer reads
// the same names in the report and in the discrepancy.
@Schema(description = "Albarán de compra que el ERP Externo tiene dentro del rango y que Datom no envió.")
public record UnexpectedPurchaseNote(
        @Schema(description = "Tipo de discrepancia del hallazgo", example = "NOTE_UNEXPECTED_IN_ERP")
        AuditDiscrepancyCode type,
        @Schema(description = "Clave natural del documento: ejercicio y número", example = "26/000100")
        String documentKey,
        @Schema(description = "Columna CAN del albarán en el ERP Externo", example = "B")
        @JsonProperty("CAN")
        String can,
        @Schema(description = "Columna EJEALB del albarán en el ERP Externo", example = "26")
        @JsonProperty("EJEALB")
        int ejealb,
        @Schema(description = "Columna NUMALB del albarán en el ERP Externo", example = "100")
        @JsonProperty("NUMALB")
        int numalb,
        @Schema(description = "Columna FECALB del albarán en el ERP Externo", example = "01-03-2026")
        @JsonProperty("FECALB")
        LocalDate fecalb,
        @Schema(description = "Columna CODPRO del albarán en el ERP Externo", example = "42")
        @JsonProperty("CODPRO")
        int codpro,
        @Schema(description = "Columna TOTFAC del albarán en el ERP Externo", example = "60.500000")
        @JsonProperty("TOTFAC")
        BigDecimal totfac) {

    public static UnexpectedPurchaseNote from(PurchaseNoteHeader header) {
        return new UnexpectedPurchaseNote(
                AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                header.documentKey(),
                header.can(),
                header.ejealb(),
                header.numalb(),
                header.fecalb(),
                header.codpro(),
                header.totfac());
    }
}
