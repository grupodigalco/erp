package com.digalco.erp.purchase.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The rehydrated purchase note: the state that the external ERP really holds after the
// synchronization. It keeps the names of the fields of the request, so Datom reads the same
// shape in both directions.
@Schema(description = "Albarán de compra rehidratado desde el ERP Externo, con el estado realmente persistido.")
public record PurchaseNoteDto(

        @Schema(description = "Ejercicio fiscal del albarán", example = "2026")
        Integer exercise,

        @Schema(description = "Serie de facturación: MAIN | RECTIFYING | REVERSE_CHARGE", example = "MAIN")
        String series,

        @Schema(description = "Número del albarán", example = "42")
        Integer number,

        @Schema(description = "Fechas del documento")
        Dates dates,

        @Schema(description = "Referencias externas del albarán (las tres son opcionales)")
        References references,

        @Schema(description = "Proveedor del albarán de compra")
        Provider provider,

        @Schema(description = "Nombre del agente comercial (opcional)", example = "Agente Comercial")
        String commercialAgent,

        @Schema(description = "Forma de pago y condiciones de cobro (opcional)")
        PaymentMethod paymentMethod,

        @Schema(description = "Periodicidad de facturación: DAILY | WEEKLY | MONTHLY | DEPOSIT30 (opcional)",
                example = "MONTHLY")
        String billingType,

        @Schema(description = "Configuración fiscal del documento")
        TaxConfiguration taxConfiguration,

        @Schema(description = "Totales del documento ya liquidados")
        Totals totals,

        @Schema(description = "Datos de portes y entrega (opcional)")
        ShippingDetails shippingDetails,

        @Schema(description = "Observaciones del documento")
        Observations observations,

        @Schema(description = "Divisa del documento y tipo de cambio oficial")
        Currency currency,

        @Schema(description = "Líneas del albarán de compra")
        List<Line> lines
) {

    @Schema(description = "Fechas del documento")
    public record Dates(

            @Schema(description = "Fecha de emisión del albarán (dd-MM-yyyy)", example = "01-03-2026")
            LocalDate issueDate,

            @Schema(description = "Fecha de entrega del albarán (dd-MM-yyyy)", example = "05-03-2026")
            LocalDate deliveryDate,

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

            @Schema(description = "Código del proveedor en el ERP Externo", example = "42")
            Integer code,

            @Schema(description = "Nombre comercial del proveedor (ausente: la cabecera sólo guarda el código)",
                    example = "Proveedor Uno")
            String tradeName
    ) {
    }

    @Schema(description = "Forma de pago y condiciones de cobro del albarán")
    public record PaymentMethod(

            @Schema(description = "Nombre exacto de la forma de pago", example = "Contado")
            String paymentMethod,

            @Schema(description = "Días fijos de vencimiento dentro del mes (opcional)", example = "[10, 20]")
            List<Integer> paymentDays,

            @Schema(description = "Días entre cobros consecutivos (opcional)", example = "30")
            Integer intervalDays,

            @Schema(description = "Número total de vencimientos (opcional)", example = "2")
            Integer numberOfPayments
    ) {
    }

    @Schema(description = "Configuración fiscal del albarán")
    public record TaxConfiguration(

            @Schema(description = "Código del régimen fiscal (2 caracteres)", example = "R1")
            String vatRegime,

            @Schema(description = "Exención de IVA: NONE | EXEMPT", example = "NONE")
            String vatExemption,

            @Schema(description = "Tipos impositivos aplicables al documento (puede estar vacía)")
            List<VatRate> vatRates,

            @Schema(description = "Retención de IRPF (opcional: si se omite, el documento no lleva retención)")
            Withholding withholding
    ) {
    }

    @Schema(description = "Tipo impositivo aplicable al documento")
    public record VatRate(

            @Schema(description = "Categoría de IVA del tipo impositivo: STANDARD | REDUCED | SUPER_REDUCED | "
                    + "SPECIAL | SUPER_REDUCED_SPECIAL", example = "STANDARD")
            String vatType,

            @Schema(description = "Porcentaje del tipo impositivo", example = "21.00")
            BigDecimal percentage
    ) {
    }

    @Schema(description = "Retención de IRPF aplicada al documento")
    public record Withholding(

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

            @Schema(description = "Base imponible total", example = "50.00")
            BigDecimal taxableBase,

            @Schema(description = "Cuota de IVA total", example = "10.50")
            BigDecimal taxAmount,

            @Schema(description = "Importe retenido (cero significa «sin retención», nunca null)", example = "0.00")
            BigDecimal withholdingAmount,

            @Schema(description = "Total del documento", example = "60.50")
            BigDecimal total,

            @Schema(description = "Desglose de IVA por categoría (puede estar vacío)")
            List<BreakdownLine> breakdown
    ) {
    }

    @Schema(description = "Desglose de IVA por categoría")
    public record BreakdownLine(

            @Schema(description = "Categoría de IVA de la línea del desglose", example = "STANDARD")
            String vatType,

            @Schema(description = "Porcentaje aplicado a la línea del desglose", example = "21.00")
            BigDecimal percentage,

            @Schema(description = "Base imponible de la línea del desglose", example = "50.00")
            BigDecimal taxableBase,

            @Schema(description = "Cuota de IVA de la línea del desglose", example = "10.50")
            BigDecimal taxAmount,

            @Schema(description = "Total de la línea del desglose", example = "60.50")
            BigDecimal totalAmount
    ) {
    }

    @Schema(description = "Datos de portes y entrega del albarán de compra")
    public record ShippingDetails(

            @Schema(description = "Tipo de porte: PAID | DUE", example = "PAID")
            String transportType,

            @Schema(description = "Transportista (opcional)")
            Carrier carrier,

            @Schema(description = "Peso en kilogramos (opcional)", example = "12.500")
            BigDecimal weight,

            @Schema(description = "Datos de seguimiento del envío (opcional)")
            Tracking tracking,

            @Schema(description = "Coste de portes (opcional: null significa «sin coste de portes manual»)",
                    example = "10.00")
            BigDecimal freightCost
    ) {
    }

    @Schema(description = "Transportista del envío")
    public record Carrier(

            @Schema(description = "Código del transportista en el ERP Externo", example = "7")
            Integer code,

            @Schema(description = "Nombre del transportista (ausente: la cabecera sólo guarda el código)",
                    example = "Seur")
            String name
    ) {
    }

    @Schema(description = "Datos de seguimiento del envío")
    public record Tracking(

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

            @Schema(description = "Divisa del documento: EUR | GBP | USD", example = "EUR")
            String currency,

            @Schema(description = "Tipo de cambio oficial frente al euro", example = "1.000000")
            BigDecimal exchangeRate
    ) {
    }

    @Schema(description = "Línea de un albarán de compra")
    public record Line(

            @Schema(description = "Número de línea dentro del albarán de compra", example = "1")
            Integer lineNumber,

            @Schema(description = "SKU del producto", example = "ART-1")
            String sku,

            @Schema(description = "Descripción de la línea", example = "Materia prima")
            String description,

            @Schema(description = "Peso de la línea en kilogramos", example = "1.500")
            BigDecimal weight,

            @Schema(description = "Cantidad de la línea", example = "2.000")
            BigDecimal quantity,

            @Schema(description = "Días de garantía de la línea (ausente: la línea no guarda la garantía)",
                    example = "365")
            Integer warrantyDays,

            @Schema(description = "Valoración comercial de la línea")
            Pricing pricing,

            @Schema(description = "Calificación fiscal de la línea")
            TaxInfo taxInfo,

            @Schema(description = "Números de serie unitarios (opcional; excluyente con los lotes)")
            List<String> serialNumbers,

            @Schema(description = "Asignaciones por lote (siempre vacía: la línea no guarda los lotes)")
            List<BatchAllocation> batches
    ) {
    }

    @Schema(description = "Valoración comercial de la línea")
    public record Pricing(

            @Schema(description = "Coste unitario de la línea", example = "10.00")
            BigDecimal unitCost,

            @Schema(description = "Precio unitario de la línea", example = "15.00")
            BigDecimal unitPrice,

            @Schema(description = "Descuento de la línea (opcional)")
            Discount discount
    ) {
    }

    @Schema(description = "Descuento de la línea")
    public record Discount(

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

            @Schema(description = "Categoría de IVA de la línea", example = "STANDARD")
            String vatType,

            @Schema(description = "Porcentaje de IVA de la línea", example = "21.00")
            BigDecimal vatRate
    ) {
    }

    @Schema(description = "Asignación por lote de la línea")
    public record BatchAllocation(

            @Schema(description = "Número de lote", example = "LOTE-1")
            String batchNumber,

            @Schema(description = "Cantidad del lote", example = "2.000")
            BigDecimal quantity
    ) {
    }
}
