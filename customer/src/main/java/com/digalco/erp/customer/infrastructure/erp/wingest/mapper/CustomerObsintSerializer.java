package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address.CustomerAddressMapper;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.AddressFormatter;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.ContactNameFormatter;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public final class CustomerObsintSerializer {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    public String serialize(Address address,
                     Contact contact,
                     CustomerIdentification identification) {
        ObjectNode root = MAPPER.createObjectNode();
        PhoneNumber phone = contact == null ? null : contact.phone();
        Email email = contact == null ? null : contact.email();
        root.put("fullname", contact == null
                ? ""
                : ContactNameFormatter.format(
                        contact.contactPersonFirstName() == null ? null : contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName() == null ? null : contact.contactPersonLastName().value()));
        root.put("company", identification.legalName().value());
        root.put("nif", identification.vatNumber().value());
        root.put("address", AddressFormatter.formatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value(),
                CustomerAddressMapper.CAL1_MAX));
        root.put("city", address.city().value());
        root.put("postcode", address.postalCode().value());
        root.put("state", address.province().value());
        root.put("country", address.country().name());
        root.put("iso", address.country().code().value());
        root.put("email", email == null ? "" : email.value());
        root.put("phone", phone == null ? "" : MappingUtils.nz(phone.localNumber()));

        return root.toString();
    }
}