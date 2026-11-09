package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderContactDto.toDomain()")
class ProviderContactDtoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    @DisplayName("every DTO field is carried into the domain Contact")
    void everyFieldCarried() {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                Provider3366.CONTACT_FIRST_NAME, Provider3366.CONTACT_LAST_NAME);
        Contact c = d.toDomain();
        assertThat(c.phone()).isEqualTo(PhoneNumber.create((String) null, Provider3366.PHONE));
        assertThat(c.phone().prefix())
                .as("the real provider has no international phone prefix")
                .isNull();
        assertThat(c.email()).isEqualTo(Email.create(Provider3366.EMAIL));
        assertThat(c.contactPersonFirstName())
                .isEqualTo(ContactPersonFirstName.create(Provider3366.CONTACT_FIRST_NAME));
        assertThat(c.contactPersonLastName())
                .isEqualTo(ContactPersonLastName.create(Provider3366.CONTACT_LAST_NAME));
    }

    @Test
    @DisplayName("an international phone prefix is carried verbatim")
    void phonePrefixCarried() {
        ProviderContactDto d = new ProviderContactDto(
                "+34", "981123456",
                "u" + "@" + "example.com",
                "Juan", "Pérez");
        assertThat(d.toDomain().phone()).isEqualTo(PhoneNumber.create("+34", "981123456"));
    }

    @Test
    @DisplayName("empty string for contactPersonLastName is accepted ('no surname' wire format)")
    void emptyContactPersonLastNameAccepted() {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                Provider3366.CONTACT_FIRST_NAME, "");
        assertThat(d.toDomain().contactPersonLastName().value()).isEqualTo("");
    }

    @Nested
    @DisplayName("from(Contact) — null-safe projection")
    class FromProjection {

        @Test
        @DisplayName("a Contact with absent VOs projects to null DTO fields (no NPE)")
        void absentVosProjectToNullFields() {
            ProviderContactDto dto = ProviderContactDto.from(new Contact(null, null, null, null));

            assertThat(dto).isNotNull();
            assertThat(dto.phonePrefix()).isNull();
            assertThat(dto.phoneNumber()).isNull();
            assertThat(dto.email()).isNull();
            assertThat(dto.contactPersonFirstName()).isNull();
            assertThat(dto.contactPersonLastName()).isNull();
        }
    }

    @Nested
    @DisplayName("DTO-level Bean Validation constraints")
    class BeanValidationConstraints {

        @Test
        @DisplayName("malformed email in DTO is caught by @Email before reaching the VO layer")
        void malformedEmailRejected() {
            ProviderContactDto d = new ProviderContactDto(
                    null, Provider3366.PHONE,
                    "not-an-email",
                    Provider3366.CONTACT_FIRST_NAME, Provider3366.CONTACT_LAST_NAME);
            Set<ConstraintViolation<ProviderContactDto>> violations = validator.validate(d);
            assertThat(violations)
                    .anySatisfy(v -> assertThat(v.getPropertyPath().toString()).isEqualTo("email"));
        }
    }
}
