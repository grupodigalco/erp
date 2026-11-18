package com.digalco.erp.shared.application.mapper;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;

import java.util.Set;

public final class ContactDtoMapper {

    private static final Set<String> ABSENT_NAME_MARKERS = Set.of(".", "-");

    private ContactDtoMapper() {
    }

    public static Contact toDomain(String phonePrefix, String phoneNumber, String email,
            String contactPersonFirstName, String contactPersonLastName) {
        PhoneNumber phone = phoneNumber == null || phoneNumber.isBlank()
                ? null
                : PhoneNumber.create(phonePrefix, phoneNumber);
        Email domainEmail = email == null || email.isBlank()
                ? null
                : Email.create(email);
        String firstName = normalizedName(contactPersonFirstName);
        String lastName = normalizedName(contactPersonLastName);
        if (phone == null && domainEmail == null && firstName == null && lastName == null) {
            return null;
        }
        return Contact.create(
                phone,
                domainEmail,
                firstName == null ? null : ContactPersonFirstName.create(firstName),
                lastName == null ? null : ContactPersonLastName.create(lastName));
    }

    private static String normalizedName(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || ABSENT_NAME_MARKERS.contains(trimmed)) {
            return null;
        }
        return trimmed;
    }
}
