package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

@Schema(description = "Datos de un proveedor enviado por Datom para sincronizarlo en el ERP Externo.")
public record ProviderDto(

        @NotNull
        @Valid
        @Schema(description = ProviderSchemaDescriptions.PROVIDER_IDENTIFICATION_DESC)
        ProviderIdentificationDto identification,

        @NotNull
        @Valid
        @Schema(description = ProviderSchemaDescriptions.PROVIDER_COMMERCIAL_DESC)
        ProviderCommercialDto commercial,

        @NotNull
        @Valid
        @Schema(description = "Forma de pago del proveedor y, si aplica, días fijos de vencimiento.")
        ProviderPaymentMethodDto paymentMethod,

        @Valid
        @Schema(description = "Dirección postal del proveedor (opcional: si se omite, el proveedor se sincroniza sin dirección).")
        ProviderAddressDto billingAddress,

        @Valid
        @Schema(description = "Datos de contacto del proveedor (opcional: si se omite, el proveedor se sincroniza sin persona de contacto).")
        ProviderContactDto contact,

        @NotNull
        @Schema(description = "Fecha de alta del proveedor en Datom (obligatoria: el bridge rechaza nulls con 422, dd-MM-yyyy HH:mm:ss)",
                example = "02-11-2026 11:55:49", type = "string", requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDateTime registrationDate,

        @Schema(description = "Observaciones o notas libres del proveedor (sin límite de longitud)", example = "Nota")
        String notes,

        @Schema(description = "Indica si el proveedor está activo en Datom (true) o de baja lógica (false)", example = "true")
        boolean active
) {

    public Provider toDomain() {
        return Provider.create(
                identification.toDomain(),
                commercial.toDomain(),
                paymentMethod.toDomain(),
                billingAddress == null ? null : billingAddress.toDomain(),
                contact == null ? null : contact.toDomain(),
                RegistrationDate.of(DateTime.of(registrationDate)),
                notes,
                active);
    }
}