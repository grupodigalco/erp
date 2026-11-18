package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerContactDto.toDomain()")
class CustomerContactDtoTest {

    private static final String PHONE = "981123456";
    private static final String EMAIL = "u@example.com";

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
        CustomerContactDto d = new CustomerContactDto(
                "+34", PHONE, EMAIL,
                "Juan", "Pérez");
        Contact c = d.toDomain();
        assertThat(c.phone()).isEqualTo(PhoneNumber.create("+34", PHONE));
        assertThat(c.email()).isEqualTo(Email.create(EMAIL));
        assertThat(c.contactPersonFirstName()).isEqualTo(ContactPersonFirstName.create("Juan"));
        assertThat(c.contactPersonLastName()).isEqualTo(ContactPersonLastName.create("Pérez"));
    }

    @ParameterizedTest(name = "placeholder first name ({0}) → absent VO")
    @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
    @DisplayName("a placeholder first name is absence — no VO is built")
    void placeholderFirstName_isAbsence(String raw) {
        CustomerContactDto d = new CustomerContactDto(
                "+34", PHONE, EMAIL,
                raw, "Pérez");

        assertThat(d.toDomain().contactPersonFirstName())
                .as("a blank / '.' / '-' first name means 'not provided' — the VO is absent")
                .isNull();
    }

    @ParameterizedTest(name = "placeholder last name ({0}) → absent VO")
    @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
    @DisplayName("a placeholder last name is absence — no VO is built")
    void placeholderLastName_isAbsence(String raw) {
        CustomerContactDto d = new CustomerContactDto(
                "+34", PHONE, EMAIL,
                "Juan", raw);

        assertThat(d.toDomain().contactPersonLastName())
                .as("a blank / '.' / '-' last name means 'not provided' — the VO is absent")
                .isNull();
    }

    @Test
    @DisplayName("only the first name is carried")
    void onlyFirstNameCarried() {
        CustomerContactDto d = new CustomerContactDto(
                "+34", PHONE, EMAIL,
                "Juan", null);

        assertThat(d.toDomain().contactPersonFirstName().value()).isEqualTo("Juan");
        assertThat(d.toDomain().contactPersonLastName()).isNull();
    }

    @Test
    @DisplayName("only the last name is carried")
    void onlyLastNameCarried() {
        CustomerContactDto d = new CustomerContactDto(
                "+34", PHONE, EMAIL,
                null, "Pérez");

        assertThat(d.toDomain().contactPersonFirstName()).isNull();
        assertThat(d.toDomain().contactPersonLastName().value()).isEqualTo("Pérez");
    }

    @Test
    @DisplayName("a contact with no data at all → toDomain returns null (no contact)")
    void allEmpty_returnsNull() {
        CustomerContactDto d = new CustomerContactDto(
                null, null, null,
                null, null);

        assertThat(d.toDomain())
                .as("nothing to sync — there is no contact")
                .isNull();
    }

    @Test
    @DisplayName("a contact with only placeholders → toDomain returns null (no contact)")
    void allPlaceholders_returnsNull() {
        CustomerContactDto d = new CustomerContactDto(
                null, null, null,
                ".", "-");

        assertThat(d.toDomain())
                .as("only placeholders — there is no contact")
                .isNull();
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

        @Test
        @DisplayName("a null Contact projects to a null DTO")
        void nullContactProjectsToNullDto() {
            assertThat(CustomerContactDto.from(null)).isNull();
        }
    }

    @Nested
    @DisplayName("DTO-level Bean Validation constraints")
    class BeanValidationConstraints {

        @Test
        @DisplayName("an absent contact person first name is NOT a Bean Validation violation — the name is optional")
        void absentFirstNameIsNotAViolation() {
            CustomerContactDto d = new CustomerContactDto(
                    "+34", PHONE, EMAIL,
                    null, "Pérez");
            Set<ConstraintViolation<CustomerContactDto>> violations = validator.validate(d);
            assertThat(violations)
                    .as("the first name is optional — no @NotBlank violation")
                    .isEmpty();
        }

        @Test
        @DisplayName("both contact person names absent → no violation at all")
        void bothNamesAbsentIsNotAViolation() {
            CustomerContactDto d = new CustomerContactDto(
                    "+34", PHONE, EMAIL,
                    null, null);
            Set<ConstraintViolation<CustomerContactDto>> violations = validator.validate(d);
            assertThat(violations)
                    .as("both names are optional — an all-empty name pair is not a violation")
                    .isEmpty();
        }
    }
}
