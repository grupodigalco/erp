package com.digalco.erp.shared.infrastructure.http;

import io.swagger.v3.oas.annotations.media.Schema;

// The single error body of the bridge (ADR-050 + ADR-058): every expected failure of the
// domain and every failure of the transport leaves through here, always with this shape.
@Schema(description = "Respuesta de error del puente.")
public record ErrorResponse(

        @Schema(description = "Código de error estable del puente", example = "validation")
        String error,

        @Schema(description = "Mensaje legible del error", example = "Invalid sales note: 'number' value '9101': is not a valid note number")
        String message
) {
}
