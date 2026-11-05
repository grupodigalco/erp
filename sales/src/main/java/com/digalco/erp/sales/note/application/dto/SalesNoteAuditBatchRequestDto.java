package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Auditoría de consistencia por lotes: un rango de fechas de emisión y los albaranes que Datom ha enviado.")
public record SalesNoteAuditBatchRequestDto(

        @NotNull
        @Schema(description = "Fecha de emisión inicial del rango, inclusive", example = "2026-01-01")
        LocalDate from,

        @NotNull
        @Schema(description = "Fecha de emisión final del rango, inclusive", example = "2026-01-31")
        LocalDate to,

        @NotNull
        @Valid
        @Schema(description = "Albaranes que Datom ha enviado y que se auditan contra el ERP Externo")
        List<SalesNoteDto> notes
) {
}
