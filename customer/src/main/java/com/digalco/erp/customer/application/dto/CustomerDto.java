package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Datos de un cliente enviado por Datom para sincronizarlo en el ERP Externo.
 * Estructura anidada en 5 DTOs temáticos (identificación, comercial, forma
 * de pago, dirección de facturación, contacto) más metadatos sueltos
 * (fecha de alta, notas, estado activo).
 */
@Schema(description = "Datos de un cliente enviado por Datom para sincronizarlo en el ERP Externo.")
public record CustomerDto(

        @NotNull
        @Valid
        @Schema(description = "Identificación fiscal y nombres legales del cliente.")
        CustomerIdentificationDto identification,

        @NotNull
        @Valid
        @Schema(description = "Datos comerciales y de facturación del cliente (sin forma de pago, que va aparte).")
        CustomerCommercialDto commercial,

        @NotNull
        @Valid
        @Schema(description = "Forma de pago del cliente y, si aplica, días fijos de vencimiento.")
        CustomerPaymentMethodDto paymentMethod,

        @Valid
        @Schema(description = "Dirección postal del cliente (opcional: si se omite, el cliente se sincroniza sin dirección).")
        CustomerAddressDto billingAddress,

        @Valid
        @Schema(description = "Datos de contacto del cliente (opcional: si se omite, el cliente se sincroniza sin persona de contacto).")
        CustomerContactDto contact,

        @NotNull
        @Schema(description = "Fecha de alta del cliente en Datom (obligatoria: el bridge rechaza nulls con 422)",
                example = "15-01-2024 09:30:00", type = "string", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonFormat(pattern = DateTime.FORMAT)
        LocalDateTime registrationDate,

        @Schema(description = "Observaciones o notas libres del cliente (sin límite de longitud)")
        String notes,

        @Schema(description = "Indica si el cliente está activo en Datom (true) o de baja lógica (false)", example = "true")
        boolean active
) {
}
