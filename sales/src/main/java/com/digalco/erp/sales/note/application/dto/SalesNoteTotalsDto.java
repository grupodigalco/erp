package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Totales del albarán, ya liquidados por Datom.")
public record SalesNoteTotalsDto(

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Base imponible total", example = "1215.00")
        BigDecimal taxableBase,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Cuota de IVA total", example = "255.15")
        BigDecimal taxAmount,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Importe retenido (cero significa «sin retención», nunca null)", example = "0.00")
        BigDecimal withholdingAmount,

        @NotNull
        @Digits(integer = 15, fraction = 2)
        @Schema(description = "Total del documento", example = "1470.15")
        BigDecimal total,

        @NotNull
        @Valid
        @Schema(description = "Desglose de IVA por tipo impositivo (puede estar vacío)",
                example = "[{\"vatType\":\"STANDARD\",\"percentage\":21.00,\"taxableBase\":1215.00,"
                        + "\"taxAmount\":255.15,\"totalAmount\":1470.15}]")
        List<SalesNoteVatBreakdownLineDto> breakdown
) {
}
