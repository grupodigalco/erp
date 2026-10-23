package com.digalco.erp.provider.application.dto;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Datos de contacto del proveedor: teléfono, email y persona de contacto.")
public record ProviderContactDto(

        @Schema(description = "Prefijo internacional del teléfono (1-4 dígitos precedidos de '+'). Null para teléfonos domésticos sin prefijo internacional.", example = "+34", nullable = true)
        @Pattern(regexp = "\\+\\d{1,4}")
        String phonePrefix,

        @Schema(description = "Número de teléfono local (sólo dígitos, máximo 15 según E.164)",
                example = "981123456", maxLength = 15)
        @Pattern(regexp = "\\d+")
        String phoneNumber,

        @Schema(description = "Correo electrónico del proveedor", example = "user" + "@" + "example.com")
        @Email
        String email,

        @Schema(description = "Nombre de la persona de contacto del proveedor (no puede estar vacío)", example = "Juan")
        @NotBlank
        String contactPersonFirstName,

        @Schema(description = "Apellido de la persona de contacto del proveedor. Puede estar vacío (algunas personas no tienen apellido).", example = "Pérez")
        String contactPersonLastName
) {

    public static ProviderContactDto from(Contact contact) {
        if (contact == null) {
            return null;
        }
        PhoneNumber phone = contact.phone();
        com.digalco.erp.shared.domain.valueobjects.contact.Email email = contact.email();
        ContactPersonFirstName firstName = contact.contactPersonFirstName();
        ContactPersonLastName lastName = contact.contactPersonLastName();
        return new ProviderContactDto(
                phone == null || phone.prefix() == null ? null : phone.prefix().value(),
                phone == null ? null : phone.subscriberNumber(),
                email == null ? null : email.value(),
                firstName == null ? null : firstName.value(),
                lastName == null ? null : lastName.value()
        );
    }

    public Contact toDomain() {
        return Contact.create(
                PhoneNumber.create(phonePrefix, phoneNumber),
                com.digalco.erp.shared.domain.valueobjects.contact.Email.create(email),
                ContactPersonFirstName.create(contactPersonFirstName),
                ContactPersonLastName.create(contactPersonLastName));
    }
}