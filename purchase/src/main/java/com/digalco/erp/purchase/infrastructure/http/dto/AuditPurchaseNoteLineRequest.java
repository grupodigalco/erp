package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteLineCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Línea de un albarán de compra a auditar")
public record AuditPurchaseNoteLineRequest(

        @Schema(description = "Número de línea dentro del albarán de compra", example = "1")
        @NotNull
        Integer lineNumber,

        @Schema(description = "Código del artículo de la línea", example = "ART-1")
        @NotNull
        String productCode,

        @Schema(description = "Cantidad de la línea", example = "2.000000")
        @NotNull
        BigDecimal quantity,

        @Schema(description = "Precio unitario de la línea", example = "15.00")
        @NotNull
        BigDecimal unitPrice,

        @Schema(description = "Importe de la línea", example = "30.00")
        @NotNull
        BigDecimal subtotal,

        @Schema(description = "Descripción de la línea (opcional)", example = "raw material")
        String description
) {

    public AuditPurchaseNoteLineCommand toCommand() {
        return new AuditPurchaseNoteLineCommand(
                lineNumber,
                productCode,
                quantity,
                unitPrice,
                subtotal,
                description);
    }
}
