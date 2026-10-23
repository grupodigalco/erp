package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerContactDto.toDomain()")
class CustomerContactDtoTest {

    @Test
    @DisplayName("every DTO field is carried into the domain Contact")
    void everyFieldCarried() {
        CustomerContactDto d = new CustomerContactDto(
                "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "Pérez");
        Contact c = d.toDomain();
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

    @Nested
    @DisplayName("from(Contact) — null-safe projection")
    class FromProjection {

        @Test
        @DisplayName("a Contact with absent VOs projects to null DTO fields (no NPE)")
        void absentVosProjectToNullFields() {
            CustomerContactDto dto = CustomerContactDto.from(new Contact(null, null, null, null));

            assertThat(dto).isNotNull();
            assertThat(dto.phonePrefix()).isNull();
            assertThat(dto.phoneNumber()).isNull();
            assertThat(dto.email()).isNull();
            assertThat(dto.contactPersonFirstName()).isNull();
            assertThat(dto.contactPersonLastName()).isNull();
        }
    }
}
