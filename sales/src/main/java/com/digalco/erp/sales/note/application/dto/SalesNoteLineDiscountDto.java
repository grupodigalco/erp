package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Descuento aplicado a una línea del albarán.")
public record SalesNoteLineDiscountDto(

        @NotBlank
        @Schema(description = "Tipo de descuento: NONE | PERCENTAGE_CASCADE | FIXED_AMOUNT", example = "PERCENTAGE_CASCADE")
        String kind,

        @Schema(description = "Pasos de la cascada de porcentajes (sólo para PERCENTAGE_CASCADE)", example = "[10.00, 5.00]")
        List<BigDecimal> percentageSteps,

        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Importe fijo del descuento (sólo para FIXED_AMOUNT)", example = "12.50")
        BigDecimal fixedAmount
) {
}
