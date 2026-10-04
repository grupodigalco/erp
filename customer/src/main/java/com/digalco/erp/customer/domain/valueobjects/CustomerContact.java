package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;

public record CustomerContact(
        PhoneNumber phone,
        Email email,
        ContactPersonFirstName contactPersonFirstName,
        ContactPersonLastName contactPersonLastName) {

    public static CustomerContact create(
            PhoneNumber phone,
            Email email,
            ContactPersonFirstName contactPersonFirstName,
            ContactPersonLastName contactPersonLastName) {
        return new CustomerContact(phone, email, contactPersonFirstName, contactPersonLastName);
    }
}