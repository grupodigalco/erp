package com.digalco.erp.sales.note.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "Albarán de venta enviado por Datom para materializarlo en el ERP Externo.")
public record SalesNoteDto(

        @NotNull
        @Schema(description = "Ejercicio fiscal del albarán", example = "2026")
        Integer exercise,

        @NotNull
        @Schema(description = "Serie de facturación: MAIN | RECTIFYING | REVERSE_CHARGE", example = "MAIN")
        String series,

        @NotNull
        @Schema(description = "Número del albarán", example = "42")
        Integer number,

        @NotNull
        @Valid
        @Schema(description = "Fechas del documento (sólo la fecha de pedido es obligatoria)")
        SalesNoteDatesDto dates,

        @NotNull
        @Valid
        @Schema(description = "Referencias externas del albarán (todas opcionales)")
        SalesNoteReferencesDto references,

        @NotNull
        @Valid
        @Schema(description = "Cliente del albarán")
        SalesNoteCustomerDto customer,

        @Schema(description = "Nombre del agente comercial (opcional)", example = "Agente Comercial")
        String commercialAgent,

        @Valid
        @Schema(description = "Forma de pago y condiciones de cobro (opcional)")
        SalesNotePaymentMethodDto paymentMethod,

        @Schema(description = "Periodicidad de facturación: DAILY | WEEKLY | MONTHLY | DEPOSIT30 (opcional)",
                example = "MONTHLY")
        String billingType,

        @NotNull
        @Valid
        @Schema(description = "Configuración fiscal del documento")
        SalesNoteTaxConfigurationDto taxConfiguration,

        @NotNull
        @Valid
        @Schema(description = "Totales ya liquidados por Datom")
        SalesNoteTotalsDto totals,

        @Valid
        @Schema(description = "Datos de portes y entrega (opcional)")
        SalesNoteShippingDetailsDto shippingDetails,

        @NotNull
        @Valid
        @Schema(description = "Observaciones del documento")
        SalesNoteObservationsDto observations,

        @NotNull
        @Valid
        @Schema(description = "Divisa del documento y tipo de cambio oficial")
        SalesNoteCurrencyDto currency,

        @Valid
        @Schema(description = "Líneas del albarán (obligatorio: al menos una línea; un albarán sin líneas se rechaza)")
        List<SalesNoteLineDto> lines
) {
}
