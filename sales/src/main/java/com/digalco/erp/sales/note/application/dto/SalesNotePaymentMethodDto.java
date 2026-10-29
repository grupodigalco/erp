package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@Schema(description = "Forma de pago y condiciones de cobro del albarán.")
public record SalesNotePaymentMethodDto(

        @NotBlank
        @Schema(description = "Nombre exacto de la forma de pago", example = "Transferencia Bancaria")
        String paymentMethod,

        @Schema(description = "Días fijos de vencimiento dentro del mes (opcional)", example = "[10, 20]")
        List<Integer> paymentDays,

        @Schema(description = "Días entre cobros consecutivos (opcional)", example = "30")
        Integer intervalDays,

        @Schema(description = "Número total de vencimientos (opcional)", example = "2")
        Integer numberOfPayments
) {
}
