package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerContactDto.toDomain()")
class CustomerContactDtoTest {

    @Test
    @DisplayName("every DTO field is carried into the domain CustomerContact")
    void everyFieldCarried() {
        CustomerContactDto d = new CustomerContactDto(
                "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "Pérez");
        CustomerContact c = d.toDomain();
        assertThat(c.phone()).isEqualTo(PhoneNumber.create("+34", "981123456"));
        assertThat(c.email()).isEqualTo(Email.create("u" + "@" + "example.com"));
        assertThat(c.contactPersonFirstName()).isEqualTo(ContactPersonFirstName.create("Juan"));
        assertThat(c.contactPersonLastName()).isEqualTo(ContactPersonLastName.create("Pérez"));
    }

    @Test
    @DisplayName("empty string for contactPersonLastName is accepted ('sin apellido' wire format)")
    void emptyContactPersonLastNameAccepted() {
        CustomerContactDto d = new CustomerContactDto(
                "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "");
        assertThat(d.toDomain().contactPersonLastName().value()).isEqualTo("");
    }
}
