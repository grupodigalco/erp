package com.digalco.erp.catalog.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos de un producto enviado por Datom para sincronizarlo en el ERP Externo.")
public record ProductDto(

        @Schema(description = "Código (SKU) del producto en Datom", example = "PROD-0001")
        String sku,

        @Schema(description = "Nombre comercial del producto", example = "Taladro percutor 800W")
        String name,

        @Schema(description = "Descripción ampliada del producto (texto libre)")
        String description,

        @Schema(description = "Días de garantía del producto; si se omite, el producto se sincroniza sin garantía",
                example = "24")
        Integer warrantyDays,

        @Schema(description = "Indica si el producto está obsoleto en Datom (true) o vigente (false)", example = "false")
        boolean obsolete,

        @Schema(description = "Observaciones o notas libres del producto (sin límite de longitud)")
        String notes,

        @Schema(description = "Categoría del producto en el catálogo", example = "HERRAMIENTAS")
        String category,

        @Schema(description = "Tipo de producto en el catálogo", example = "CATALOGO")
        String type,

        @Schema(description = "Indica si el producto se gestiona por número de serie (true) o no (false)", example = "true")
        boolean serialTracked,

        @Schema(description = "Código Intrastat del producto; si se omite, se usa el valor por defecto '1' (sin aduana)",
                example = "1")
        String intrastatCode
) {
}
