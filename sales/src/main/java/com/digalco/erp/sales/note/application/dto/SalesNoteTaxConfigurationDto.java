package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "Configuración fiscal del albarán.")
public record SalesNoteTaxConfigurationDto(

        @NotBlank
        @Schema(description = "Código del régimen fiscal (2 caracteres)", example = "RE")
        String vatRegime,

        @NotBlank
        @Schema(description = "Exención de IVA: NONE | EXEMPT", example = "NONE")
        String vatExemption,

        @NotNull
        @Valid
        @Schema(description = "Tipos impositivos aplicables al documento (puede estar vacía)",
                example = "[{\"vatType\":\"STANDARD\",\"rate\":21.00}]")
        List<SalesNoteVatRateDto> vatRates,

        @Valid
        @Schema(description = "Retención de IRPF (opcional: si se omite, el documento no lleva retención)")
        SalesNoteWithholdingDto withholding
) {
}
