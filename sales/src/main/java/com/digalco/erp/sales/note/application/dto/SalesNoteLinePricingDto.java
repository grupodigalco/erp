package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Valoración comercial de una línea del albarán.")
public record SalesNoteLinePricingDto(

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Coste unitario", example = "800.00")
        BigDecimal unitCost,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Precio unitario", example = "1200.00")
        BigDecimal unitPrice,

        @Valid
        @Schema(description = "Descuento de la línea (opcional: null significa «sin descuento»)",
                example = "{\"kind\":\"NONE\"}")
        SalesNoteLineDiscountDto discount
) {
}
