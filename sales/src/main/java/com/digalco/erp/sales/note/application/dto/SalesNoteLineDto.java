package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Línea del albarán.")
public record SalesNoteLineDto(

        @NotNull
        @Valid
        @Schema(description = "Posición jerárquica de la línea")
        SalesNoteLineHierarchyDto hierarchy,

        @NotBlank
        @Schema(description = "SKU del producto", example = "SKU-0001")
        String sku,

        @NotBlank
        @Schema(description = "Descripción de la línea", example = "Producto A")
        String description,

        @NotNull
        @Digits(integer = 15, fraction = 3)
        @Schema(description = "Peso de la línea en kilogramos", example = "1.500")
        BigDecimal weight,

        @Schema(description = "Código Intrastat / partida arancelaria (opcional)", example = "8471")
        String intrastatCode,

        @NotNull
        @Digits(integer = 15, fraction = 3)
        @Schema(description = "Cantidad de la línea (admite valores negativos para líneas de abono)",
                example = "2.000")
        BigDecimal quantity,

        @NotNull
        @Valid
        @Schema(description = "Cobertura de garantía de la línea")
        SalesNoteWarrantyDto warranty,

        @NotNull
        @Valid
        @Schema(description = "Valoración comercial de la línea")
        SalesNoteLinePricingDto pricing,

        @NotNull
        @Valid
        @Schema(description = "Calificación fiscal de la línea")
        SalesNoteLineTaxInfoDto taxInfo,

        @Schema(description = "Números de serie unitarios (opcional; excluyente con los lotes)")
        List<String> serialNumbers,

        @Valid
        @Schema(description = "Asignaciones por lote (opcional; excluyente con los números de serie)")
        List<SalesNoteBatchAllocationDto> batches
) {
}
