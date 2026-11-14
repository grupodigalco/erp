package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Línea de un albarán de compra")
public record PurchaseNoteLineRequest(

        @NotNull
        @Schema(description = "Número de línea dentro del albarán de compra", example = "1")
        Integer lineNumber,

        @NotBlank
        @Schema(description = "SKU del producto", example = "ART-1")
        String sku,

        @NotBlank
        @Schema(description = "Descripción de la línea", example = "Materia prima")
        String description,

        @NotNull
        @Schema(description = "Peso de la línea en kilogramos", example = "1.500")
        BigDecimal weight,

        @NotNull
        @Schema(description = "Cantidad de la línea (admite valores negativos en un albarán rectificativo)",
                example = "2.000")
        BigDecimal quantity,

        @Schema(description = "Días de garantía de la línea (opcional; -1 significa «sin garantía»)",
                example = "365")
        Integer warrantyDays,

        @NotNull
        @Valid
        @Schema(description = "Valoración comercial de la línea")
        PricingRequest pricing,

        @NotNull
        @Valid
        @Schema(description = "Calificación fiscal de la línea")
        TaxInfoRequest taxInfo,

        @Schema(description = "Números de serie unitarios (opcional; excluyente con los lotes)")
        List<String> serialNumbers,

        @Valid
        @Schema(description = "Asignaciones por lote (opcional; excluyente con los números de serie)")
        List<BatchAllocationRequest> batches
) {

    public PurchaseNoteCommand.Line toCommand() {
        return new PurchaseNoteCommand.Line(
                lineNumber,
                sku,
                description,
                weight,
                quantity,
                warrantyDays,
                pricing == null ? null : pricing.toCommand(),
                taxInfo == null ? null : taxInfo.toCommand(),
                serialNumbers,
                batches == null ? List.of() : batches.stream().map(BatchAllocationRequest::toCommand).toList());
    }

    @Schema(description = "Valoración comercial de la línea")
    public record PricingRequest(

            @NotNull
            @Schema(description = "Coste unitario de la línea", example = "10.00")
            BigDecimal unitCost,

            @NotNull
            @Schema(description = "Precio unitario de la línea", example = "15.00")
            BigDecimal unitPrice,

            @Valid
            @Schema(description = "Descuento de la línea (opcional)")
            DiscountRequest discount
    ) {
        public PurchaseNoteCommand.Pricing toCommand() {
            return new PurchaseNoteCommand.Pricing(unitCost, unitPrice,
                    discount == null ? null : discount.toCommand());
        }
    }

    @Schema(description = "Descuento de la línea")
    public record DiscountRequest(

            @NotBlank
            @Schema(description = "Tipo de descuento: NONE | PERCENTAGE_CASCADE | FIXED_AMOUNT", example = "NONE")
            String kind,

            @Schema(description = "Escalones porcentuales del descuento en cascada (opcional)", example = "[10, 5]")
            List<BigDecimal> percentageSteps,

            @Schema(description = "Importe del descuento de importe fijo (opcional)", example = "5.00")
            BigDecimal fixedAmount
    ) {
        public PurchaseNoteCommand.Discount toCommand() {
            return new PurchaseNoteCommand.Discount(kind, percentageSteps, fixedAmount);
        }
    }

    @Schema(description = "Calificación fiscal de la línea")
    public record TaxInfoRequest(

            @NotBlank
            @Schema(description = "Categoría de IVA de la línea", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje de IVA de la línea", example = "21.00")
            BigDecimal vatRate
    ) {
        public PurchaseNoteCommand.TaxInfo toCommand() {
            return new PurchaseNoteCommand.TaxInfo(vatType, vatRate);
        }
    }

    @Schema(description = "Asignación por lote de la línea")
    public record BatchAllocationRequest(

            @NotBlank
            @Schema(description = "Número de lote", example = "LOTE-1")
            String batchNumber,

            @NotNull
            @Schema(description = "Cantidad del lote", example = "2.000")
            BigDecimal quantity
    ) {
        public PurchaseNoteCommand.BatchAllocation toCommand() {
            return new PurchaseNoteCommand.BatchAllocation(batchNumber, quantity);
        }
    }
}
