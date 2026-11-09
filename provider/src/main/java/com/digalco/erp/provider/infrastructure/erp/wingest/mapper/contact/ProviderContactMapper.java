package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityContact;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.ContactColumnTranslator;

public final class ProviderContactMapper {

    // Caps mirror @Column(length=...) on ProviderEntityContact. PERCON is
    // varchar(100) here and varchar(50) in the customer table.
    static final int EMAIL_MAX = 100;
    static final int PERCON_MAX = 100;
    static final int TEL1_MAX = 20;

    private ProviderContactMapper() {
    }

    public static void toEntity(ProviderEntity entity, Contact contact) {
        if (contact == null) {
            return;
        }
        ProviderEntityContact w = entity.getContact();
        ContactColumnTranslator.Columns columns =
                ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);
        w.setTel1(columns.tel1());
        w.setTel2("");
        w.setEmail(columns.email());
        w.setPercon(columns.percon());
    }

    public static Contact toDomain(ProviderEntityContact w) {
        return ContactColumnTranslator.toDomain(w.getTel1(), w.getEmail(), w.getPercon());
    }
}
