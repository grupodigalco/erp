package com.digalco.erp.customer.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos de contacto del cliente: teléfono, email y persona de contacto
 * (nombre y apellido separados).
 */
@Schema(description = "Datos de contacto del cliente: teléfono, email y persona de contacto.")
public record CustomerContactDto(

        @Schema(description = "Teléfono del cliente. Sólo dígitos, sin prefijo de país (que viaja aparte en billingAddress.addressCountryCode). Máximo 15 dígitos según E.164.", example = "981123456")
        @Pattern(regexp = "\\d+")
        @Size(max = 15)
        String phone,

        @Schema(description = "Correo electrónico del cliente", example = "[email protected]")
        @Email
        String email,

        @Schema(description = "Nombre de la persona de contacto del cliente", example = "Juan")
        String contactPersonFirstName,

        @Schema(description = "Apellido de la persona de contacto del cliente", example = "Pérez")
        String contactPersonLastName
) {

    /**
     * Builds a DTO from a domain {@link com.digalco.erp.customer.domain.valueobjects.CustomerContact}.
     * All fields are nullable primitives in the domain VO; pass-through.
     */
    public static CustomerContactDto from(com.digalco.erp.customer.domain.valueobjects.CustomerContact contact) {
        return new CustomerContactDto(
                contact.phone(),
                contact.email(),
                contact.contactPersonFirstName(),
                contact.contactPersonLastName()
        );
    }
}
