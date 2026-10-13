package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;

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
        return new Contact(phone, email, contactPersonFirstName, contactPersonLastName);
    }
}
