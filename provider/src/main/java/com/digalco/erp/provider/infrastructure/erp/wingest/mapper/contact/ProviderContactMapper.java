package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityContact;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

public final class ProviderContactMapper {

    private static final int EMAIL_MAX = 100;
    private static final int PERCON_MAX = 100;
    private static final int TEL1_MAX = 20;

    private ProviderContactMapper() {
    }

    public static void toEntity(ProviderEntity entity, Contact contact) {
        if (contact == null) {
            return;
        }
        ProviderEntityContact w = entity.getContact();
        PhoneNumber phone = contact.phone();
        Email email = contact.email();
        ContactPersonFirstName firstName = contact.contactPersonFirstName();
        w.setTel1(MappingUtils.truncate(phone == null ? "" : MappingUtils.nz(phone.localNumber()), TEL1_MAX));
        w.setTel2("");
        w.setEmail(MappingUtils.truncate(email == null ? "" : email.value(), EMAIL_MAX));
        w.setPercon(MappingUtils.truncate(
                ProviderContactNameFormatter.format(
                        firstName == null ? null : firstName.value(),
                        contact.contactPersonLastName() == null ? null : contact.contactPersonLastName().value()),
                PERCON_MAX));
    }

    public static Contact toDomain(ProviderEntityContact w) {
        // Read path (ADR-007 §3.7): the canonical constructor is the bypass —
        // a legacy malformed EMAIL or a TEL1 longer than the VO limit must
        // load verbatim, not 500. valueObjectOrNull only skips the
        // construction for a blank column, so absence is null instead of a
        // VO holding "".
        return new Contact(
                MappingUtils.valueObjectOrNull(w.getTel1(), value -> new PhoneNumber(null, value)),
                MappingUtils.valueObjectOrNull(w.getEmail(), Email::new),
                MappingUtils.valueObjectOrNull(w.getPercon(), ContactPersonFirstName::new),
                null);
    }
}
