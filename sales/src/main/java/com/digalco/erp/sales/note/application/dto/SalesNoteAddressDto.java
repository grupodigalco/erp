package com.digalco.erp.sales.note.application.dto;

import com.digalco.erp.shared.application.dto.CountryDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

@Schema(description = "Dirección de entrega del albarán.")
public record SalesNoteAddressDto(

        @Schema(description = "Sigla del tipo de vía (2 caracteres: PZ = Plaza, CL = Calle, AV = Avenida, etc.)",
                example = "PZ")
        String streetType,

        @Schema(description = "Nombre de la vía (calle, plaza, avenida, etc.)", example = "ALCALDE JOSÉ NAYA")
        String streetName,

        @Schema(description = "Número de la dirección", example = "7")
        String streetNumber,

        @Schema(description = "Piso o planta de la dirección", example = "4º")
        String floor,

        @Schema(description = "Letra o identificador de puerta dentro del piso", example = "E")
        String apartment,

        @Schema(description = "Población o ciudad de la dirección", example = "ARTEIXO")
        String city,

        @Schema(description = "Código postal de la dirección (el formato depende del país)", example = "15690")
        String postalCode,

        @Schema(description = "Provincia o estado de la dirección", example = "CORUÑA, A")
        String province,

        @Valid
        @Schema(description = "País de la dirección (código ISO 3166-1 alpha-2 + nombre)",
                example = "{\"countryCode\":\"ES\",\"name\":\"España\"}")
        CountryDto country
) {
}
