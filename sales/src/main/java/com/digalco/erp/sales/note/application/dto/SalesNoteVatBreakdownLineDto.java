package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Línea del desglose de IVA del documento.")
public record SalesNoteVatBreakdownLineDto(

        @NotBlank
        @Schema(description = "Categoría de IVA: STANDARD | REDUCED | SUPER_REDUCED | SPECIAL "
                + "| SUPER_REDUCED_SPECIAL", example = "STANDARD")
        String vatType,

        @NotNull
        @Digits(integer = 3, fraction = 2)
        @Schema(description = "Porcentaje aplicado a esta línea del desglose", example = "21.00")
        BigDecimal percentage,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Base imponible de esta línea del desglose", example = "1215.00")
        BigDecimal taxableBase,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Cuota de IVA de esta línea del desglose", example = "255.15")
        BigDecimal taxAmount,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Importe total de esta línea del desglose", example = "1470.15")
        BigDecimal totalAmount
) {
}
