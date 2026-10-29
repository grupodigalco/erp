package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Transportista del envío.")
public record SalesNoteCarrierDto(

        @NotNull
        @Schema(description = "Código del transportista", example = "7")
        Integer code,

        @NotBlank
        @Schema(description = "Nombre del transportista", example = "Transportista Rápido")
        String name
) {
}
