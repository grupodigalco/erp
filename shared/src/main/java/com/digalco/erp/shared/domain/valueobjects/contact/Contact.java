package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record Contact(
        PhoneNumber phone,
        Email email,
        ContactPersonFirstName contactPersonFirstName,
        ContactPersonLastName contactPersonLastName) {

    public Contact {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Contact create(
            PhoneNumber phone,
            Email email,
            ContactPersonFirstName contactPersonFirstName,
            ContactPersonLastName contactPersonLastName) {
        // A present-but-blank name VO is rejected: an empty string is absence,
        // and absence travels as null — the validated path never admits a VO
        // holding an empty string (the bypass constructor stays permissive).
        if (contactPersonFirstName != null) {
            requireText(contactPersonFirstName.value(), "contactPersonFirstName");
        }
        if (contactPersonLastName != null) {
            requireText(contactPersonLastName.value(), "contactPersonLastName");
        }
        return new Contact(phone, email, contactPersonFirstName, contactPersonLastName);
    }

    private static void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException(fieldName);
        }
    }
}
