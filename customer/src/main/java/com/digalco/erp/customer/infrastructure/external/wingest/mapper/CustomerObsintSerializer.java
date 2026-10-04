package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public final class CustomerObsintSerializer {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    public String serialize(CustomerAddress address,
                     CustomerContact contact,
                     CustomerIdentification identification) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("fullname", contact == null
                ? ""
                : concatContactName(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName().value()));
        root.put("company", identification.legalName().value());
        root.put("nif", identification.vatNumber().value());
        root.put("address", AddressFormatter.formatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value()));
        root.put("city", address.city().value());
        root.put("postcode", address.postalCode().value());
        root.put("state", address.province().value());
        root.put("country", address.country().name());
        root.put("iso", address.country().code().value());
        root.put("email", contact == null ? "" : contact.email().value());
        root.put("phone", contact == null ? "" : contact.phone().localNumber());

        return root.toString();
    }

    private static String concatContactName(String first, String last) {
        if (last == null || last.isBlank()) {
            return first;
        }
        return first + " " + last;
    }
}