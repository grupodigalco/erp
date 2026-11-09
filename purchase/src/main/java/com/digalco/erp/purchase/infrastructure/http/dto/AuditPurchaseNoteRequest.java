package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteLineCommand;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Datos del albarán de compra a auditar contra el ERP Externo")
public record AuditPurchaseNoteRequest(

        @Schema(description = "Ejercicio fiscal del albarán de compra", example = "2026")
        @NotNull
        Integer exercise,

        @Schema(description = "Número del albarán de compra", example = "42")
        @NotNull
        Integer number,

        @Schema(description = "Fecha de emisión del albarán de compra (dd-MM-yyyy)", example = "01-03-2026")
        @NotNull
        @JsonFormat(pattern = Date.FORMAT)
        LocalDate issueDate,

        @Schema(description = "Código del proveedor del albarán de compra", example = "42")
        @NotNull
        Integer providerCode,

        @Schema(description = "Código de la forma de pago del albarán de compra", example = "C1")
        @NotNull
        String paymentMethodCode,

        @Schema(description = "Base imponible del albarán de compra", example = "30.00")
        @NotNull
        BigDecimal taxableBase,

        @Schema(description = "Cuota de IVA del albarán de compra", example = "6.30")
        @NotNull
        BigDecimal vatAmount,

        @Schema(description = "Importe total del albarán de compra", example = "36.30")
        @NotNull
        BigDecimal totalAmount,

        @Schema(description = "Líneas del albarán de compra")
        @NotNull
        @Valid
        List<AuditPurchaseNoteLineRequest> lines
) {

    public AuditPurchaseNoteCommand toCommand() {
        return new AuditPurchaseNoteCommand(
                exercise,
                number,
                // The channel is a Wingest detail of the purchase note: it never travels on the
                // public contract, and the command normalises its absence to the default one.
                null,
                issueDate,
                providerCode,
                paymentMethodCode,
                taxableBase,
                vatAmount,
                totalAmount,
                lines == null ? List.of() : lines.stream().map(AuditPurchaseNoteLineRequest::toCommand).toList());
    }
}
