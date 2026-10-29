package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Cobertura de garantía de una línea.")
public record SalesNoteWarrantyDto(

        @NotBlank
        @Schema(description = "Tipo de garantía: NONE | STANDARD | RETURN_PERIOD | EXTENDED | IN_SITU", example = "STANDARD")
        String type,

        @Schema(description = "Días de cobertura de la garantía", example = "365")
        Integer days
) {
}
