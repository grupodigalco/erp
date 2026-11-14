package com.digalco.erp.purchase.infrastructure.http.dto;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Datos del albarán de compra")
public record PurchaseNoteRequest(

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
        DatesRequest dates,

        @NotNull
        @Valid
        @Schema(description = "Referencias externas del albarán (todas opcionales)")
        ReferencesRequest references,

        @NotNull
        @Valid
        @Schema(description = "Proveedor del albarán de compra")
        ProviderRequest provider,

        @Schema(description = "Nombre del agente comercial (opcional)", example = "Agente Comercial")
        String commercialAgent,

        @Valid
        @Schema(description = "Forma de pago y condiciones de cobro (opcional)")
        PaymentMethodRequest paymentMethod,

        @Schema(description = "Periodicidad de facturación: DAILY | WEEKLY | MONTHLY | DEPOSIT30 (opcional)",
                example = "MONTHLY")
        String billingType,

        @NotNull
        @Valid
        @Schema(description = "Configuración fiscal del documento")
        TaxConfigurationRequest taxConfiguration,

        @NotNull
        @Valid
        @Schema(description = "Totales ya liquidados por Datom")
        TotalsRequest totals,

        @Valid
        @Schema(description = "Datos de portes y entrega (opcional)")
        ShippingDetailsRequest shippingDetails,

        @NotNull
        @Valid
        @Schema(description = "Observaciones del documento")
        ObservationsRequest observations,

        @NotNull
        @Valid
        @Schema(description = "Divisa del documento y tipo de cambio oficial")
        CurrencyRequest currency,

        @NotNull
        @Valid
        @Schema(description = "Líneas del albarán de compra (al menos una línea)")
        List<PurchaseNoteLineRequest> lines
) {

    public PurchaseNoteCommand toCommand() {
        return new PurchaseNoteCommand(
                exercise,
                series,
                number,
                dates == null ? null : dates.toCommand(),
                references == null ? null : references.toCommand(),
                provider == null ? null : provider.toCommand(),
                commercialAgent,
                paymentMethod == null ? null : paymentMethod.toCommand(),
                billingType,
                taxConfiguration == null ? null : taxConfiguration.toCommand(),
                totals == null ? null : totals.toCommand(),
                shippingDetails == null ? null : shippingDetails.toCommand(),
                observations == null ? null : observations.toCommand(),
                currency == null ? null : currency.toCommand(),
                lines == null ? List.of() : lines.stream().map(PurchaseNoteLineRequest::toCommand).toList());
    }

    @Schema(description = "Fechas del documento")
    public record DatesRequest(

            @Schema(description = "Fecha de emisión del albarán (dd-MM-yyyy)", example = "01-03-2026")
            LocalDate issueDate,

            @Schema(description = "Fecha de entrega del albarán (dd-MM-yyyy)", example = "05-03-2026")
            LocalDate deliveryDate,

            @NotNull
            @Schema(description = "Fecha de pedido del albarán (dd-MM-yyyy)", example = "25-02-2026")
            LocalDate orderDate
    ) {
        public PurchaseNoteCommand.Dates toCommand() {
            return new PurchaseNoteCommand.Dates(issueDate, deliveryDate, orderDate);
        }
    }

    @Schema(description = "Referencias externas del albarán")
    public record ReferencesRequest(

            @Schema(description = "Referencia del pedido del proveedor (opcional)", example = "PED-1")
            String orderReference,

            @Schema(description = "Referencia del pedido del cliente (opcional)", example = "CLI-1")
            String customerOrderReference,

            @Schema(description = "Referencia del pedido web (opcional)", example = "WEB-1")
            String webOrderReference
    ) {
        public PurchaseNoteCommand.References toCommand() {
            return new PurchaseNoteCommand.References(orderReference, customerOrderReference, webOrderReference);
        }
    }

    @Schema(description = "Proveedor del albarán de compra")
    public record ProviderRequest(

            @NotNull
            @Schema(description = "Código del proveedor en el ERP Externo", example = "42")
            Integer code,

            @NotBlank
            @Schema(description = "Nombre comercial del proveedor", example = "Proveedor Uno")
            String tradeName
    ) {
        public PurchaseNoteCommand.Provider toCommand() {
            return new PurchaseNoteCommand.Provider(code, tradeName);
        }
    }

    @Schema(description = "Forma de pago y condiciones de cobro del albarán")
    public record PaymentMethodRequest(

            @NotBlank
            @Schema(description = "Nombre exacto de la forma de pago", example = "Contado")
            String paymentMethod,

            @Schema(description = "Días fijos de vencimiento dentro del mes (opcional)", example = "[10, 20]")
            List<Integer> paymentDays,

            @Schema(description = "Días entre cobros consecutivos (opcional)", example = "30")
            Integer intervalDays
    ) {
        public PurchaseNoteCommand.PaymentMethod toCommand() {
            return new PurchaseNoteCommand.PaymentMethod(paymentMethod, paymentDays, intervalDays, null);
        }
    }

    @Schema(description = "Configuración fiscal del albarán")
    public record TaxConfigurationRequest(

            @NotBlank
            @Schema(description = "Código del régimen fiscal (2 caracteres)", example = "R1")
            String vatRegime,

            @NotBlank
            @Schema(description = "Exención de IVA: NONE | EXEMPT", example = "NONE")
            String vatExemption,

            @NotNull
            @Valid
            @Schema(description = "Tipos impositivos aplicables al documento (puede estar vacía)")
            List<VatRateRequest> vatRates,

            @Valid
            @Schema(description = "Retención de IRPF (opcional: si se omite, el documento no lleva retención)")
            WithholdingRequest withholding
    ) {
        public PurchaseNoteCommand.TaxConfiguration toCommand() {
            return new PurchaseNoteCommand.TaxConfiguration(vatRegime, vatExemption,
                    vatRates == null ? List.of() : vatRates.stream().map(VatRateRequest::toCommand).toList(),
                    withholding == null ? null : withholding.toCommand());
        }
    }

    @Schema(description = "Tipo impositivo aplicable al documento")
    public record VatRateRequest(

            @NotBlank
            @Schema(description = "Categoría de IVA del tipo impositivo: STANDARD | REDUCED | SUPER_REDUCED | "
                    + "SPECIAL | SUPER_REDUCED_SPECIAL", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje del tipo impositivo", example = "21.00")
            BigDecimal percentage
    ) {
        public PurchaseNoteCommand.VatRate toCommand() {
            return new PurchaseNoteCommand.VatRate(vatType, percentage);
        }
    }

    @Schema(description = "Retención de IRPF del albarán")
    public record WithholdingRequest(

            @NotNull
            @Schema(description = "Porcentaje de la retención de IRPF", example = "15.00")
            BigDecimal rate,

            @Schema(description = "Base imponible de la retención", example = "30.00")
            BigDecimal base,

            @Schema(description = "Importe retenido", example = "4.50")
            BigDecimal amount
    ) {
        public PurchaseNoteCommand.Withholding toCommand() {
            return new PurchaseNoteCommand.Withholding(rate, base, amount);
        }
    }

    @Schema(description = "Totales del albarán de compra")
    public record TotalsRequest(

            @NotNull
            @Schema(description = "Base imponible total", example = "30.00")
            BigDecimal taxableBase,

            @NotNull
            @Schema(description = "Cuota de IVA total", example = "6.30")
            BigDecimal taxAmount,

            @NotNull
            @Schema(description = "Importe retenido (cero significa «sin retención», nunca null)",
                    example = "0.00")
            BigDecimal withholdingAmount,

            @NotNull
            @Schema(description = "Total del documento", example = "36.30")
            BigDecimal total,

            @NotNull
            @Valid
            @Schema(description = "Desglose de IVA por categoría (puede estar vacío)")
            List<BreakdownLineRequest> breakdown
    ) {
        public PurchaseNoteCommand.Totals toCommand() {
            return new PurchaseNoteCommand.Totals(taxableBase, taxAmount, withholdingAmount, total,
                    breakdown == null ? List.of() : breakdown.stream().map(BreakdownLineRequest::toCommand).toList());
        }
    }

    @Schema(description = "Desglose de IVA por categoría")
    public record BreakdownLineRequest(

            @NotBlank
            @Schema(description = "Categoría de IVA de la línea del desglose", example = "STANDARD")
            String vatType,

            @NotNull
            @Schema(description = "Porcentaje aplicado a la línea del desglose", example = "21.00")
            BigDecimal percentage,

            @NotNull
            @Schema(description = "Base imponible de la línea del desglose", example = "30.00")
            BigDecimal taxableBase,

            @NotNull
            @Schema(description = "Cuota de IVA de la línea del desglose", example = "6.30")
            BigDecimal taxAmount,

            @NotNull
            @Schema(description = "Total de la línea del desglose", example = "36.30")
            BigDecimal totalAmount
    ) {
        public PurchaseNoteCommand.BreakdownLine toCommand() {
            return new PurchaseNoteCommand.BreakdownLine(vatType, percentage, taxableBase, taxAmount, totalAmount);
        }
    }

    @Schema(description = "Datos de portes y entrega del albarán de compra")
    public record ShippingDetailsRequest(

            @NotBlank
            @Schema(description = "Tipo de porte: PAID | DUE", example = "PAID")
            String transportType,

            @Valid
            @Schema(description = "Transportista (opcional)")
            CarrierRequest carrier,

            @Schema(description = "Peso en kilogramos (opcional)", example = "12.500")
            BigDecimal weight,

            @Valid
            @Schema(description = "Datos de seguimiento del envío (opcional)")
            TrackingRequest tracking,

            @Schema(description = "Coste de portes (opcional: null significa «sin coste de portes manual»)",
                    example = "10.00")
            BigDecimal freightCost
    ) {
        public PurchaseNoteCommand.ShippingDetails toCommand() {
            return new PurchaseNoteCommand.ShippingDetails(transportType,
                    carrier == null ? null : carrier.toCommand(), weight,
                    tracking == null ? null : tracking.toCommand(), freightCost);
        }
    }

    @Schema(description = "Transportista del envío")
    public record CarrierRequest(

            @NotBlank
            @Schema(description = "Código del transportista en el ERP Externo", example = "7")
            String code,

            @NotBlank
            @Schema(description = "Nombre del transportista", example = "Seur")
            String name
    ) {
        public PurchaseNoteCommand.Carrier toCommand() {
            return new PurchaseNoteCommand.Carrier(code, name);
        }
    }

    @Schema(description = "Datos de seguimiento del envío")
    public record TrackingRequest(

            @NotBlank
            @Schema(description = "Código de seguimiento del envío", example = "TRK-1")
            String code,

            @Schema(description = "URL de seguimiento del envío (opcional)", example = "https://envio.example/1")
            String url
    ) {
        public PurchaseNoteCommand.Tracking toCommand() {
            return new PurchaseNoteCommand.Tracking(code, url);
        }
    }

    @Schema(description = "Observaciones del albarán de compra")
    public record ObservationsRequest(

            @Schema(description = "Observaciones públicas del albarán (opcional)", example = "Entregado en obra")
            String publicObservations,

            @Schema(description = "Observaciones internas del albarán (opcional)", example = "Pendiente de revisar")
            String internalObservations
    ) {
        public PurchaseNoteCommand.Observations toCommand() {
            return new PurchaseNoteCommand.Observations(publicObservations, internalObservations);
        }
    }

    @Schema(description = "Divisa del documento y tipo de cambio oficial")
    public record CurrencyRequest(

            @NotBlank
            @Schema(description = "Divisa del documento: EUR | GBP | USD", example = "EUR")
            String currency,

            @Schema(description = "Tipo de cambio oficial frente al euro (opcional)", example = "1.000000")
            BigDecimal exchangeRate
    ) {
        public PurchaseNoteCommand.Currency toCommand() {
            return new PurchaseNoteCommand.Currency(currency, exchangeRate);
        }
    }
}
