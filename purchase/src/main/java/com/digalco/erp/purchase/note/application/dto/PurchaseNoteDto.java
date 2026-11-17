package com.digalco.erp.purchase.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The canonical purchase note: the payload Datom sends and the rehydrated note the bridge answers
// with. It keeps the names of the fields of the published contract, so Datom reads the same shape
// in both directions.
@Schema(description = "Albarán de compra: el payload que Datom envía y el albarán rehidratado que devuelve "
        + "la sincronización.")
public record PurchaseNoteDto(

        @NotNull
        @Schema(description = "Ejercicio fiscal del albarán de compra", example = "2026")
        Integer exercise,

        @NotBlank
        @Schema(description = "Serie de facturación: MAIN | RECTIFYING | REVERSE_CHARGE", example = "MAIN")
        String series,

        @NotNull
        @Schema(description = "Número del albarán de compra", example = "42")
        Integer number,

        @NotNull
        @Valid
        @Schema(description = "Fechas del documento (sólo la fecha de pedido es obligatoria)")
        Dates dates,

        @NotNull
        @Valid
        @Schema(description = "Referencias externas del albarán (las tres son opcionales)")
        References references,

        @NotNull
        @Valid
        @Schema(description = "Proveedor del albarán de compra")
        Provider provider,

        @Schema(description = "Nombre del agente comercial (opcional)", example = "Agente Comercial")
        String commercialAgent,

        @Valid
        @Schema(description = "Forma de pago y condiciones de cobro (opcional)")
        PaymentMethod paymentMethod,

        @Schema(description = "Periodicidad de facturación: DAILY | WEEKLY | MONTHLY | DEPOSIT30 (opcional)",
                example = "MONTHLY")
        String billingType,

        @NotNull
        @Valid
        @Schema(description = "Configuración fiscal del documento")
        TaxConfiguration taxConfiguration,

        @NotNull
        @Valid
        @Schema(description = "Totales del documento ya liquidados")
        Totals totals,

        @Valid
        @Schema(description = "Datos de portes y entrega (opcional)")
        ShippingDetails shippingDetails,

        @NotNull
        @Valid
        @Schema(description = "Observaciones del documento")
        Observations observations,

        @NotNull
        @Valid
        @Schema(description = "Divisa del documento y tipo de cambio oficial")
        Currency currency,

        @NotNull
        @Valid
        @Schema(description = "Líneas del albarán de compra (al menos una línea)")
        List<Line> lines
) {

    @Schema(description = "Fechas del documento (sólo la fecha de pedido es obligatoria)")
    public record Dates(

            @Schema(description = "Fecha de emisión del albarán (dd-MM-yyyy)", example = "01-03-2026")
            LocalDate issueDate,

            @Schema(description = "Fecha de entrega del albarán (dd-MM-yyyy)", example = "05-03-2026")
            LocalDate deliveryDate,

            @NotNull
            @Schema(description = "Fecha de pedido del albarán (dd-MM-yyyy)", example = "25-02-2026")
            LocalDate orderDate
    ) {
    }

    @Schema(description = "Referencias externas del albarán (las tres son opcionales)")
    public record References(

            @Schema(description = "Referencia del pedido del proveedor (opcional)", example = "PED-1")
            String orderReference,

            @Schema(description = "Referencia del pedido del cliente (opcional)", example = "CLI-1")
            String customerOrderReference,

            @Schema(description = "Referencia del pedido web (opcional)", example = "WEB-1")
            String webOrderReference
    ) {
    }

    @Schema(description = "Proveedor del albarán de compra")
    public record Provider(

            @NotNull
            @Schema(description = "Código del proveedor en el ERP Externo", example = "42")
            Integer code,

            @NotBlank
            @Schema(description = "Nombre comercial del proveedor (ausente: la cabecera sólo guarda el código)",
                    example = "Proveedor Uno")
            String tradeName
    ) {
    }

    @Schema(description = "Forma de pago y condiciones de cobro del albarán")
    public record PaymentMethod(

            @NotBlank
            @Schema(description = "Nombre exacto de la forma de pago", example = "Contado")
            String paymentMethod,

            @Schema(description = "Días fijos de vencimiento dentro del mes (opcional)", example = "[10, 20]")
            List<Integer> paymentDays,

            @Schema(description = "Días entre cobros consecutivos (opcional)", example = "30")
            Integer intervalDays,

            @Schema(description = "Número total de vencimientos (opcional; sólo se rehidrata, nunca se escribe)",
                    example = "2")
            Integer numberOfPayments
    ) {
    }

    @Schema(description = "Configuración fiscal del albarán")
    public record TaxConfiguration(

            @NotBlank
            @Schema(description = "Código del régimen fiscal (2 caracteres)", example = "R1")
            String vatRegime,

            @NotBlank
            @Schema(description = "Exención de IVA: NONE | EXEMPT", example = "NONE")
            String vatExemption,

            @NotNull
            @Valid
            @Schema(description = "Tipos impositivos aplicables al documento (puede estar vacía)")
            List<VatRate> vatRates,

            @Valid
            @Schema(description = "Retención de IRPF (opcional: si se omite, el documento no lleva retención)")
            Withholding withholding
    ) {
    }

    @Schema(description = "Tipo impositivo aplicable al documento")
    public record VatRate(

            @NotBlank
            @Schema(description = "Categoría de IVA del tipo impositivo: STANDARD | REDUCED | SUPER_REDUCED | "
                    + "SPECIAL | SUPER_REDUCED_SPECIAL", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje del tipo impositivo", example = "21.00")
            BigDecimal percentage
    ) {
    }

    @Schema(description = "Retención de IRPF aplicada al documento")
    public record Withholding(

            @NotNull
            @Schema(description = "Porcentaje de retención de IRPF", example = "15.00")
            BigDecimal rate,

            @Schema(description = "Base imponible de la retención (opcional)", example = "30.00")
            BigDecimal base,

            @Schema(description = "Importe retenido (opcional)", example = "4.50")
            BigDecimal amount
    ) {
    }

    @Schema(description = "Totales del albarán de compra")
    public record Totals(

            @NotNull
            @Schema(description = "Base imponible total", example = "50.00")
            BigDecimal taxableBase,

            @NotNull
            @Schema(description = "Cuota de IVA total", example = "10.50")
            BigDecimal taxAmount,

            @NotNull
            @Schema(description = "Importe retenido (cero significa «sin retención», nunca null)", example = "0.00")
            BigDecimal withholdingAmount,

            @NotNull
            @Schema(description = "Total del documento", example = "60.50")
            BigDecimal total,

            @NotNull
            @Valid
            @Schema(description = "Desglose de IVA por categoría (puede estar vacío)")
            List<BreakdownLine> breakdown
    ) {
    }

    @Schema(description = "Desglose de IVA por categoría")
    public record BreakdownLine(

            @NotBlank
            @Schema(description = "Categoría de IVA de la línea del desglose", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje aplicado a la línea del desglose", example = "21.00")
            BigDecimal percentage,

            @NotNull
            @Schema(description = "Base imponible de la línea del desglose", example = "50.00")
            BigDecimal taxableBase,

            @NotNull
            @Schema(description = "Cuota de IVA de la línea del desglose", example = "10.50")
            BigDecimal taxAmount,

            @NotNull
            @Schema(description = "Total de la línea del desglose", example = "60.50")
            BigDecimal totalAmount
    ) {
    }

    @Schema(description = "Datos de portes y entrega del albarán de compra")
    public record ShippingDetails(

            @NotBlank
            @Schema(description = "Tipo de porte: PAID | DUE", example = "PAID")
            String transportType,

            @Valid
            @Schema(description = "Transportista (opcional)")
            Carrier carrier,

            @Schema(description = "Peso en kilogramos (opcional)", example = "12.500")
            BigDecimal weight,

            @Valid
            @Schema(description = "Datos de seguimiento del envío (opcional)")
            Tracking tracking,

            @Schema(description = "Coste de portes (opcional: null significa «sin coste de portes manual»)",
                    example = "10.00")
            BigDecimal freightCost
    ) {
    }

    @Schema(description = "Transportista del envío")
    public record Carrier(

            @NotNull
            @Schema(description = "Código del transportista en el ERP Externo", example = "7")
            Integer code,

            @NotBlank
            @Schema(description = "Nombre del transportista (ausente: la cabecera sólo guarda el código)",
                    example = "Seur")
            String name
    ) {
    }

    @Schema(description = "Datos de seguimiento del envío")
    public record Tracking(

            @NotBlank
            @Schema(description = "Código de seguimiento del envío", example = "TRK-1")
            String code,

            @Schema(description = "URL de seguimiento del envío (ausente: la cabecera sólo guarda el código)",
                    example = "https://envio.example/1")
            String url
    ) {
    }

    @Schema(description = "Observaciones del albarán de compra")
    public record Observations(

            @Schema(description = "Observaciones públicas del albarán (opcional)", example = "Entregado en obra")
            String publicObservations,

            @Schema(description = "Observaciones internas del albarán (opcional)", example = "Pendiente de revisar")
            String internalObservations
    ) {
    }

    @Schema(description = "Divisa del documento y tipo de cambio oficial")
    public record Currency(

            @NotBlank
            @Schema(description = "Divisa del documento: EUR | GBP | USD", example = "EUR")
            String currency,

            @Schema(description = "Tipo de cambio oficial frente al euro", example = "1.000000")
            BigDecimal exchangeRate
    ) {
    }

    @Schema(description = "Línea de un albarán de compra")
    public record Line(

            @NotNull
            @Schema(description = "Número de línea dentro del albarán de compra", example = "1")
            Integer lineNumber,

            @NotBlank
            @Schema(description = "SKU del producto", example = "ART-1")
            String sku,

            @NotBlank
            @Schema(description = "Descripción de la línea", example = "Materia prima")
            String description,

            @NotNull
            @Schema(description = "Peso de la línea en kilogramos", example = "1.500")
            BigDecimal weight,

            @NotNull
            @Schema(description = "Cantidad de la línea (admite valores negativos en un albarán rectificativo)",
                    example = "2.000")
            BigDecimal quantity,

            @Schema(description = "Días de garantía de la línea (opcional; -1 significa «sin garantía»; ausente: "
                    + "la línea no guarda la garantía)", example = "365")
            Integer warrantyDays,

            @NotNull
            @Valid
            @Schema(description = "Valoración comercial de la línea")
            Pricing pricing,

            @NotNull
            @Valid
            @Schema(description = "Calificación fiscal de la línea")
            TaxInfo taxInfo,

            @Schema(description = "Números de serie unitarios (opcional; excluyente con los lotes)")
            List<String> serialNumbers,

            @Valid
            @Schema(description = "Asignaciones por lote (opcional; excluyente con los números de serie; "
                    + "siempre vacía: la línea no guarda los lotes)")
            List<BatchAllocation> batches
    ) {
    }

    @Schema(description = "Valoración comercial de la línea")
    public record Pricing(

            @NotNull
            @Schema(description = "Coste unitario de la línea", example = "10.00")
            BigDecimal unitCost,

            @NotNull
            @Schema(description = "Precio unitario de la línea", example = "15.00")
            BigDecimal unitPrice,

            @Valid
            @Schema(description = "Descuento de la línea (opcional)")
            Discount discount
    ) {
    }

    @Schema(description = "Descuento de la línea")
    public record Discount(

            @NotBlank
            @Schema(description = "Tipo de descuento: NONE | PERCENTAGE_CASCADE | FIXED_AMOUNT", example = "NONE")
            String kind,

            @Schema(description = "Escalones porcentuales del descuento en cascada (opcional)", example = "[10, 5]")
            List<BigDecimal> percentageSteps,

            @Schema(description = "Importe del descuento de importe fijo (opcional)", example = "5.00")
            BigDecimal fixedAmount
    ) {
    }

    @Schema(description = "Calificación fiscal de la línea")
    public record TaxInfo(

            @NotBlank
            @Schema(description = "Categoría de IVA de la línea", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje de IVA de la línea", example = "21.00")
            BigDecimal vatRate
    ) {
    }

    @Schema(description = "Asignación por lote de la línea")
    public record BatchAllocation(

            @NotBlank
            @Schema(description = "Número de lote", example = "LOTE-1")
            String batchNumber,

            @NotNull
            @Schema(description = "Cantidad del lote", example = "2.000")
            BigDecimal quantity
    ) {
    }
}
