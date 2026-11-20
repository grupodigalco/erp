package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Asignación de cantidad de una línea a un lote concreto.")
public record SalesNoteBatchAllocationDto(

        @NotBlank
        @Schema(description = "Número de lote", example = "LOTE-9101")
        String batchNumber,

        @NotNull
        @Digits(integer = 15, fraction = 3)
        @Schema(description = "Cantidad asignada al lote (admite valores negativos en abonos)", example = "1.000")
        BigDecimal quantity
) {
}
