package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityContact;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.ContactColumnTranslator;

public final class ContactMapper {

    // Caps mirror @Column(length=...) on CustomerEntityContact.
    static final int EMAIL_MAX = 100;
    static final int PERCON_MAX = 50;
    static final int TEL1_MAX = 20;

    private ContactMapper() {
    }

    public static void toEntity(CustomerEntity entity, Contact contact) {
        if (contact == null) {
            return;
        }
        CustomerEntityContact w = entity.getContact();
        ContactColumnTranslator.Columns columns =
                ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);
        w.setTel1(columns.tel1());
        w.setEmail(columns.email());
        w.setPercon(columns.percon());
    }

    public static Contact toDomain(CustomerEntityContact w) {
        return ContactColumnTranslator.toDomain(w.getTel1(), w.getEmail(), w.getPercon());
    }
}
