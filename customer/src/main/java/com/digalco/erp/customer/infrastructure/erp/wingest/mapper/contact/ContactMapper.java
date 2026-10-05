package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityContact;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;

public final class ContactMapper {

    private static final int EMAIL_MAX = 100;
    private static final int PERCON_MAX = 50;

    private ContactMapper() {
    }

    public static void toEntity(CustomerEntity entity, CustomerContact contact) {
        if (contact == null) {
            return;
        }
        CustomerEntityContact w = entity.getContact();
        w.setTel1(contact.phone().localNumber());
        w.setEmail(MappingUtils.truncate(contact.email().value(), EMAIL_MAX));
        w.setPercon(MappingUtils.truncate(
                ContactNameFormatter.format(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName().value()),
                PERCON_MAX));
    }

    public static CustomerContact toDomain(CustomerEntityContact w) {
        return new CustomerContact(
                new PhoneNumber(null, MappingUtils.nz(w.getTel1())),
                new Email(MappingUtils.nz(w.getEmail())),
                new ContactPersonFirstName(MappingUtils.nz(w.getPercon())),
                null);
    }
}