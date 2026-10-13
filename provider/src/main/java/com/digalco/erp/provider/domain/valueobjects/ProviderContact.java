package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;

public record ProviderContact(
        PhoneNumber phone,
        Email email,
        ContactPersonFirstName contactPersonFirstName,
        ContactPersonLastName contactPersonLastName) {

    public static ProviderContact create(
            PhoneNumber phone,
            Email email,
            ContactPersonFirstName contactPersonFirstName,
            ContactPersonLastName contactPersonLastName) {
        return new ProviderContact(phone, email, contactPersonFirstName, contactPersonLastName);
    }
}