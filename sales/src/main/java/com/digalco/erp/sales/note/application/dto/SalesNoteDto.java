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
        @Schema(description = "Número del albarán", example = "9101")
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

        @Schema(description = "Nombre del agente comercial (opcional)", example = "DIGALCO")
        String commercialAgent,

        @Valid
        @Schema(description = "Forma de pago y condiciones de cobro (opcional)")
        SalesNotePaymentMethodDto paymentMethod,

        @Schema(description = "Periodicidad de facturación: DAILY | WEEKLY | MONTHLY | DEPOSIT30 (opcional)",
                example = "MONTHLY")
        String billingType,

        @NotNull
        @Valid
        @Schema(description = "Configuración fiscal del documento",
                example = "{\"vatRegime\":\"RE\",\"vatExemption\":\"NONE\","
                        + "\"vatRates\":[{\"vatType\":\"STANDARD\",\"rate\":21.00}]}")
        SalesNoteTaxConfigurationDto taxConfiguration,

        @NotNull
        @Valid
        @Schema(description = "Totales ya liquidados por Datom")
        SalesNoteTotalsDto totals,

        @Valid
        @Schema(description = "Datos de portes y entrega (opcional)",
                example = "{\"transportType\":\"PAID\",\"deliveryAddress\":{\"streetType\":\"PZ\","
                        + "\"streetName\":\"ALCALDE JOSÉ NAYA\",\"streetNumber\":\"7\",\"floor\":\"4º\","
                        + "\"apartment\":\"E\",\"city\":\"ARTEIXO\",\"postalCode\":\"15690\","
                        + "\"province\":\"CORUÑA, A\",\"country\":{\"countryCode\":\"ES\",\"name\":\"España\"}},"
                        + "\"carrier\":{\"code\":7,\"name\":\"SEUR\"},\"packageCount\":1,\"weight\":6.620,"
                        + "\"tracking\":{\"code\":\"TRK-9101\",\"url\":\"https://tracking.example.com/9101\"},"
                        + "\"freightCost\":null}")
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
        @Schema(description = "Líneas del albarán (obligatorio: al menos una línea; un albarán sin líneas se rechaza)",
                example = "[{\"hierarchy\":{\"lineNumber\":1,\"role\":\"STANDALONE\"},\"sku\":\"HP00156\","
                        + "\"description\":\"Ordenador HP 8000 Elite USDT Reacondicionado\",\"weight\":6.500,"
                        + "\"quantity\":1.000,\"warranty\":{\"type\":\"STANDARD\",\"days\":365},"
                        + "\"pricing\":{\"unitCost\":800.00,\"unitPrice\":1200.00,\"discount\":{\"kind\":\"NONE\"}},"
                        + "\"taxInfo\":{\"vatType\":\"STANDARD\",\"vatRate\":21.00},"
                        + "\"serialNumbers\":[\"HP8000ELITE-8X2R51\"],\"batches\":[]},"
                        + "{\"hierarchy\":{\"lineNumber\":2,\"role\":\"STANDALONE\"},\"sku\":\"RATUSB\","
                        + "\"description\":\"Ratón USB Reacondicionado\",\"weight\":0.120,\"quantity\":1.000,"
                        + "\"warranty\":{\"type\":\"STANDARD\",\"days\":365},"
                        + "\"pricing\":{\"unitCost\":5.00,\"unitPrice\":15.00,\"discount\":{\"kind\":\"NONE\"}},"
                        + "\"taxInfo\":{\"vatType\":\"STANDARD\",\"vatRate\":21.00},"
                        + "\"serialNumbers\":[\"RAT-5LD73M\"],\"batches\":[]}]")
        List<SalesNoteLineDto> lines
) {
}
