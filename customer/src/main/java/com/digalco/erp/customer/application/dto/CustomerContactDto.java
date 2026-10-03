package com.digalco.erp.customer.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos de contacto del cliente: teléfono (desglosado en prefijo + número),
 * email y persona de contacto (nombre y apellido separados).
 * <p>
 * El teléfono viaja como dos campos primitivos en el wire format
 * ({@code phonePrefix} + {@code phoneNumber}). El país del teléfono se
 * infiere del prefijo E.164 — el campo {@code phoneCountryCode} se ha
 * eliminado: era redundante con el prefijo y el bridge no valida la
 * correspondencia país↔prefijo (per ADR-011).
 */
@Schema(description = "Datos de contacto del cliente: teléfono, email y persona de contacto.")
public record CustomerContactDto(

        @Schema(description = "Prefijo internacional del teléfono (1-4 dígitos precedidos de '+'). Null para teléfonos domésticos sin prefijo internacional.", example = "+34", nullable = true)
        @Pattern(regexp = "\\+\\d{1,4}")
        String phonePrefix,

        @Schema(description = "Número de teléfono local (sólo dígitos, máximo 15 según E.164)", example = "981123456")
        @Pattern(regexp = "\\d+")
        @Size(max = 15)
        String phoneNumber,

        @Schema(description = "Correo electrónico del cliente", example = "user" + "@" + "example.com")
        @Email
        String email,

        @Schema(description = "Nombre de la persona de contacto del cliente (no puede estar vacío)", example = "Juan")
        @NotBlank
        String contactPersonFirstName,

        @Schema(description = "Apellido de la persona de contacto del cliente. Puede estar vacío (algunas personas no tienen apellido).", example = "Pérez")
        String contactPersonLastName
) {

    /**
     * Builds a DTO from a domain {@link com.digalco.erp.customer.domain.valueobjects.CustomerContact}.
     * Returns {@code null} when the contact itself is {@code null} (the
     * contact is optional at the aggregate level); otherwise unwraps
     * every inner VO to its primitive form. A {@code null} prefix is
     * preserved verbatim — domestic numbers carry no international
     * prefix.
     *
     * @param contact the domain contact (nullable)
     * @return a new {@code CustomerContactDto}, or {@code null} when the
     *         contact is {@code null}
     */
    public static CustomerContactDto from(com.digalco.erp.customer.domain.valueobjects.CustomerContact contact) {
        if (contact == null) {
            return null;
        }
        return new CustomerContactDto(
                contact.phone().prefix() == null ? null : contact.phone().prefix().value(),
                contact.phone().subscriberNumber(),
                contact.email().value(),
                contact.contactPersonFirstName().value(),
                contact.contactPersonLastName() == null ? null : contact.contactPersonLastName().value()
        );
    }
}