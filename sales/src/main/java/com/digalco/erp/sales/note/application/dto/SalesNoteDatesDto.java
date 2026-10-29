package com.digalco.erp.sales.note.application.dto;

import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Schema(description = "Fechas del albarán.")
public record SalesNoteDatesDto(

        @JsonFormat(pattern = Date.FORMAT)
        @Schema(description = "Fecha de emisión del albarán (opcional)", example = "15-01-2026")
        LocalDate issueDate,

        @JsonFormat(pattern = Date.FORMAT)
        @Schema(description = "Fecha de entrega (opcional)", example = "20-01-2026")
        LocalDate deliveryDate,

        @NotNull
        @JsonFormat(pattern = Date.FORMAT)
        @Schema(description = "Fecha del pedido (obligatoria)", example = "10-01-2026")
        LocalDate orderDate
) {
}
