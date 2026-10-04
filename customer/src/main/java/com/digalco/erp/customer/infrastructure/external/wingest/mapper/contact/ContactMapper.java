package com.digalco.erp.customer.infrastructure.external.wingest.mapper.contact;

import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityContact;
import com.digalco.erp.customer.infrastructure.external.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;

public final class ContactMapper {

    private static final int EMAIL_MAX = 100;
    private static final int PERCON_MAX = 50;

    private ContactMapper() {
    }

    public static void apply(CustomerEntity entity, CustomerContact contact) {
        if (contact == null) {
            return;
        }
        CustomerEntityContact w = entity.getContact();
        w.setTel1(contact.phone().localNumber());
        w.setEmail(MappingUtils.truncate(contact.email().value(), EMAIL_MAX));
        w.setPercon(MappingUtils.truncate(
                concatContactName(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName().value()),
                PERCON_MAX));
    }

    private static String concatContactName(String first, String last) {
        if (last == null || last.isBlank()) {
            return first;
        }
        return first + " " + last;
    }

    public static CustomerContact toDomain(CustomerEntityContact w) {
        return new CustomerContact(
                new PhoneNumber(null, MappingUtils.nz(w.getTel1())),
                new Email(MappingUtils.nz(w.getEmail())),
                new ContactPersonFirstName(MappingUtils.nz(w.getPercon())),
                null);
    }
}