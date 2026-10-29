package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

@Schema(description = "Divisa del documento y tipo de cambio oficial.")
public record SalesNoteCurrencyDto(

        @NotBlank
        @Schema(description = "Divisa del documento: EUR | GBP | USD", example = "EUR")
        String currency,

        @Digits(integer = 15, fraction = 6)
        @Schema(description = "Tipo de cambio oficial frente al euro (opcional; el documento se expresa siempre en su propia divisa)",
                example = "1.000000")
        BigDecimal exchangeRate
) {
}
