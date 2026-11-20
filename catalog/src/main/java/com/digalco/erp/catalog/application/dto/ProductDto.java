package com.digalco.erp.catalog.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Datos de un producto enviado por Datom para sincronizarlo en el ERP Externo.")
public record ProductDto(

        @NotBlank
        @Schema(description = "Código (SKU) del producto en Datom (obligatoria: el bridge rechaza nulls y vacíos con 400)",
                example = "HP00124", requiredMode = Schema.RequiredMode.REQUIRED)
        String sku,

        @NotBlank
        @Schema(description = "Nombre comercial del producto (obligatorio: el bridge rechaza nulls y vacíos con 400)",
                example = "Ordenador HP 8300 Elite USDT Reacondicionado", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @Schema(description = "Descripción ampliada del producto (texto libre)",
                example = "Ordenador HP 8300 Elite USDT Reacondicionado")
        String description,

        @Schema(description = "Días de garantía del producto; si se omite, el producto se sincroniza sin garantía",
                example = "365")
        Integer warrantyDays,

        @Schema(description = "Indica si el producto está obsoleto en Datom (true) o vigente (false)", example = "false")
        boolean obsolete,

        @Schema(description = "Observaciones o notas libres del producto (sin límite de longitud)",
                example = "Equipo reacondicionado - garantia 12 meses")
        String notes,

        @NotBlank
        @Schema(description = "Categoría del producto en el catálogo (obligatoria: el bridge rechaza nulls y vacíos con 400)",
                example = "Ordenador", requiredMode = Schema.RequiredMode.REQUIRED)
        String category,

        @NotBlank
        @Schema(description = "Tipo de producto en el catálogo (obligatorio: el bridge rechaza nulls y vacíos con 400). "
                + "Valores admitidos: CATALOG, SHOWCASE, KIT, PACK, PAVA, PROST, RESIDUE, SERVICE, EXTENSION, WARRANTY",
                example = "CATALOG", requiredMode = Schema.RequiredMode.REQUIRED)
        String type,

        @Schema(description = "Indica si el producto se gestiona por número de serie (true) o no (false)", example = "false")
        boolean serialTracked,

        @Schema(description = "Código Intrastat del producto; si se omite, se usa el valor por defecto '1' (sin aduana)",
                example = "84713000")
        String intrastatCode,

        @NotBlank
        @Schema(description = "Tipo impositivo de IVA del producto (obligatorio: el bridge rechaza nulls y vacíos con 400). "
                + "Valores admitidos: STANDARD | REDUCED | SUPER_REDUCED | SPECIAL | SUPER_REDUCED_SPECIAL",
                example = "STANDARD", requiredMode = Schema.RequiredMode.REQUIRED)
        String vatType
) {
}
