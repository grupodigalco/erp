package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Datos de seguimiento del envío.")
public record SalesNoteTrackingDto(

        @NotBlank
        @Schema(description = "Código de seguimiento", example = "TRK-9101")
        String code,

        @Schema(description = "URL de seguimiento del envío (opcional)", example = "https://tracking.example.com/9101")
        String url
) {
}
