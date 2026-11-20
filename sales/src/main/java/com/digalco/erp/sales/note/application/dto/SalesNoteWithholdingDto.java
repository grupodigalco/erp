package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Retención de IRPF aplicada al documento.")
public record SalesNoteWithholdingDto(

        @NotNull
        @Digits(integer = 3, fraction = 2)
        @Schema(description = "Porcentaje de retención de IRPF", example = "15.00")
        BigDecimal rate,

        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Base imponible de la retención (opcional)", example = "1215.00")
        BigDecimal base,

        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Importe retenido (opcional)", example = "182.25")
        BigDecimal amount
) {
}
