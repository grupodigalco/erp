package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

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

    public static CustomerContactDto from(CustomerContact contact) {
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

    public CustomerContact toDomain() {
        return CustomerContact.create(
                PhoneNumber.create(phonePrefix, phoneNumber),
                com.digalco.erp.shared.domain.valueobjects.contact.Email.create(email),
                ContactPersonFirstName.create(contactPersonFirstName),
                ContactPersonLastName.create(contactPersonLastName));
    }
}