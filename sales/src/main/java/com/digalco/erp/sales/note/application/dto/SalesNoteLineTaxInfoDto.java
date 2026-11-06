package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Calificación fiscal de una línea del albarán.")
public record SalesNoteLineTaxInfoDto(

        @NotBlank
        @Schema(description = "Categoría de IVA de la línea: STANDARD | REDUCED | SUPER_REDUCED | SPECIAL "
                + "| SUPER_REDUCED_SPECIAL", example = "STANDARD")
        String vatType,

        @NotNull
        @Digits(integer = 3, fraction = 2)
        @Schema(description = "Tipo impositivo aplicado a la línea", example = "21.00")
        BigDecimal vatRate
) {
}
