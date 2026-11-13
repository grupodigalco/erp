package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Schema(description = "Fechas del albarán.")
public record SalesNoteDatesDto(

        @Schema(description = "Fecha de emisión del albarán (opcional, dd-MM-yyyy)", example = "15-01-2026")
        LocalDate issueDate,

        @Schema(description = "Fecha de entrega (opcional, dd-MM-yyyy)", example = "20-01-2026")
        LocalDate deliveryDate,

        @NotNull
        @Schema(description = "Fecha del pedido (obligatoria, dd-MM-yyyy)", example = "10-01-2026")
        LocalDate orderDate
) {
}
