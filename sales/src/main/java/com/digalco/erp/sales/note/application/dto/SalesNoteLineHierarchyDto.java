package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Posición jerárquica de una línea del albarán.")
public record SalesNoteLineHierarchyDto(

        @NotNull
        @Schema(description = "Número de línea", example = "1")
        Integer lineNumber,

        @NotBlank
        @Schema(description = "Rol de la línea: STANDALONE | PACK_HEADER | PACK_COMPONENT | WORKSHOP_EXTENSION | WARRANTY_EXTENSION",
                example = "STANDALONE")
        String role,

        @Schema(description = "Número de línea del padre (obligatorio en los roles que no son STANDALONE ni PACK_HEADER)",
                example = "null", nullable = true)
        Integer parentLineNumber,

        @Schema(description = "true sólo para el componente principal de un pack (null equivale a false)",
                example = "null", nullable = true)
        Boolean mainComponent
) {
}
