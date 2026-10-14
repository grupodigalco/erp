package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityContact;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;

public final class ProviderContactMapper {

    private static final int EMAIL_MAX = 100;
    private static final int PERCON_MAX = 100;

    private ProviderContactMapper() {
    }

    public static void toEntity(ProviderEntity entity, Contact contact) {
        if (contact == null) {
            return;
        }
        ProviderEntityContact w = entity.getContact();
        w.setTel1(contact.phone().localNumber());
        w.setTel2("");
        w.setEmail(MappingUtils.truncate(contact.email().value(), EMAIL_MAX));
        w.setPercon(MappingUtils.truncate(
                ProviderContactNameFormatter.format(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName() == null ? null : contact.contactPersonLastName().value()),
                PERCON_MAX));
    }

    public static Contact toDomain(ProviderEntityContact w) {
        return new Contact(
                new PhoneNumber(null, MappingUtils.nz(w.getTel1())),
                new Email(MappingUtils.nz(w.getEmail())),
                new ContactPersonFirstName(MappingUtils.nz(w.getPercon())),
                null);
    }
}
