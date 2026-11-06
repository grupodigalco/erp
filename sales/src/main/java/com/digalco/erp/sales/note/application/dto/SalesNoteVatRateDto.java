package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Tipo impositivo aplicable al documento.")
public record SalesNoteVatRateDto(

        @NotBlank
        @Schema(description = "Categoría de IVA del producto: STANDARD | REDUCED | SUPER_REDUCED | SPECIAL "
                + "| SUPER_REDUCED_SPECIAL", example = "STANDARD")
        String vatType,

        @NotNull
        @Digits(integer = 3, fraction = 2)
        @Schema(description = "Porcentaje del tipo impositivo", example = "21.00")
        BigDecimal rate
) {
}
