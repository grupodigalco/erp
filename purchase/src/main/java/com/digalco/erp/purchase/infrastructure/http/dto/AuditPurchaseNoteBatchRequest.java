package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "Datos de la auditoría por lotes de albaranes de compra contra el ERP Externo")
public record AuditPurchaseNoteBatchRequest(

        @Schema(description = "Fecha de emisión inicial del rango auditado, inclusiva (dd-MM-yyyy)",
                example = "01-03-2026")
        @NotNull
        @JsonFormat(pattern = Date.FORMAT)
        LocalDate startDate,

        @Schema(description = "Fecha de emisión final del rango auditado, inclusiva (dd-MM-yyyy)",
                example = "31-03-2026")
        @NotNull
        @JsonFormat(pattern = Date.FORMAT)
        LocalDate endDate,

        @Schema(description = "Albaranes de compra que Datom envía y que se auditan contra el ERP Externo")
        @NotNull
        @Valid
        List<AuditPurchaseNoteRequest> notes
) {

    public AuditPurchaseNoteBatchCommand toCommand() {
        return new AuditPurchaseNoteBatchCommand(
                startDate,
                endDate,
                notes == null ? List.of() : notes.stream().map(AuditPurchaseNoteRequest::toCommand).toList());
    }
}
