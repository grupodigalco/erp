package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class ContactColumnTranslator {

    private ContactColumnTranslator() {
    }

    // The caps are the capacities of the contact columns of the table that
    // the caller writes (percon is varchar(50) for customers and
    // varchar(100) for providers) — they belong to the owning module.
    public record Columns(String tel1, String email, String percon) {
    }

    public static Columns format(Contact contact, int tel1Max, int emailMax, int perconMax) {
        PhoneNumber phone = contact.phone();
        Email email = contact.email();
        String first = contact.contactPersonFirstName() == null ? null : contact.contactPersonFirstName().value();
        String last = contact.contactPersonLastName() == null ? null : contact.contactPersonLastName().value();
        return new Columns(
                MappingUtils.truncate(phone == null ? "" : MappingUtils.nz(phone.localNumber()), tel1Max),
                MappingUtils.truncate(email == null ? "" : email.value(), emailMax),
                MappingUtils.truncate(ContactNameFormatter.format(first, last), perconMax));
    }

    public static Contact toDomain(String tel1, String email, String percon) {
        // Read path (ADR-007 §3.7): the canonical constructor is the bypass —
        // a legacy malformed EMAIL or a TEL1 longer than the VO limit must
        // load verbatim, not 500. valueObjectOrNull only skips the
        // construction for a blank column, so absence is null instead of a
        // VO holding "".
        return new Contact(
                MappingUtils.valueObjectOrNull(tel1, value -> new PhoneNumber(null, value)),
                MappingUtils.valueObjectOrNull(email, Email::new),
                MappingUtils.valueObjectOrNull(percon, ContactPersonFirstName::new),
                null);
    }
}
