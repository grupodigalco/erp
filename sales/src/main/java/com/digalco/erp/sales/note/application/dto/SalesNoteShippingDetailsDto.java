package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "Datos de portes y entrega del albarán.")
public record SalesNoteShippingDetailsDto(

        @NotBlank
        @Schema(description = "Tipo de porte: PAID | DUE", example = "PAID")
        String transportType,

        @NotNull
        @Valid
        @Schema(description = "Dirección de entrega")
        SalesNoteAddressDto deliveryAddress,

        @Valid
        @Schema(description = "Transportista (opcional)")
        SalesNoteCarrierDto carrier,

        @Schema(description = "Número de bultos (opcional)", example = "1")
        Integer packageCount,

        @Digits(integer = 15, fraction = 3)
        @Schema(description = "Peso en kilogramos (opcional)", example = "6.620")
        BigDecimal weight,

        @Valid
        @Schema(description = "Datos de seguimiento del envío (opcional)")
        SalesNoteTrackingDto tracking,

        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Coste de portes (opcional: null significa «sin coste de portes manual»)",
                example = "null", nullable = true)
        BigDecimal freightCost
) {
}
