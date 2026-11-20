package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Cliente del albarán.")
public record SalesNoteCustomerDto(

        @NotNull
        @Schema(description = "Código del cliente", example = "205")
        Integer code,

        @NotNull
        @Schema(description = "Nombre comercial del cliente", example = "GRUPO DIGALCO")
        String tradeName
) {
}
