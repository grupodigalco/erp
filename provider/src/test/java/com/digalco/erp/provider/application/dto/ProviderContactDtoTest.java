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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
                "u@example.com",
                "Juan", "Pérez");
        assertThat(d.toDomain().phone()).isEqualTo(PhoneNumber.create("+34", "981123456"));
    }

    @ParameterizedTest(name = "placeholder first name ({0}) → absent VO")
    @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
    @DisplayName("a placeholder first name is absence — no VO is built")
    void placeholderFirstName_isAbsence(String raw) {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                raw, Provider3366.CONTACT_LAST_NAME);

        assertThat(d.toDomain().contactPersonFirstName())
                .as("a blank / '.' / '-' first name means 'not provided' — the VO is absent")
                .isNull();
    }

    @ParameterizedTest(name = "placeholder last name ({0}) → absent VO")
    @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
    @DisplayName("a placeholder last name is absence — no VO is built")
    void placeholderLastName_isAbsence(String raw) {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                Provider3366.CONTACT_FIRST_NAME, raw);

        assertThat(d.toDomain().contactPersonLastName())
                .as("a blank / '.' / '-' last name means 'not provided' — the VO is absent")
                .isNull();
    }

    @Test
    @DisplayName("only the first name is carried")
    void onlyFirstNameCarried() {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                Provider3366.CONTACT_FIRST_NAME, null);

        assertThat(d.toDomain().contactPersonFirstName().value())
                .isEqualTo(Provider3366.CONTACT_FIRST_NAME);
        assertThat(d.toDomain().contactPersonLastName()).isNull();
    }

    @Test
    @DisplayName("only the last name is carried")
    void onlyLastNameCarried() {
        ProviderContactDto d = new ProviderContactDto(
                null, Provider3366.PHONE,
                Provider3366.EMAIL,
                null, Provider3366.CONTACT_LAST_NAME);

        assertThat(d.toDomain().contactPersonFirstName()).isNull();
        assertThat(d.toDomain().contactPersonLastName().value())
                .isEqualTo(Provider3366.CONTACT_LAST_NAME);
    }

    @Test
    @DisplayName("a contact with no data at all → toDomain returns null (no contact)")
    void allEmpty_returnsNull() {
        ProviderContactDto d = new ProviderContactDto(
                null, null, null,
                null, null);

        assertThat(d.toDomain())
                .as("nothing to sync — there is no contact")
                .isNull();
    }

    @Test
    @DisplayName("a contact with only placeholders → toDomain returns null (no contact)")
    void allPlaceholders_returnsNull() {
        ProviderContactDto d = new ProviderContactDto(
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
            ProviderContactDto dto = ProviderContactDto.from(new Contact(null, null, null, null));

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
            assertThat(ProviderContactDto.from(null)).isNull();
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

        @Test
        @DisplayName("an absent contact person first name is NOT a Bean Validation violation — the name is optional")
        void absentFirstNameIsNotAViolation() {
            ProviderContactDto d = new ProviderContactDto(
                    null, Provider3366.PHONE,
                    Provider3366.EMAIL,
                    null, Provider3366.CONTACT_LAST_NAME);
            Set<ConstraintViolation<ProviderContactDto>> violations = validator.validate(d);
            assertThat(violations)
                    .as("the first name is optional — no @NotBlank violation")
                    .isEmpty();
        }

        @Test
        @DisplayName("both contact person names absent → no violation at all")
        void bothNamesAbsentIsNotAViolation() {
            ProviderContactDto d = new ProviderContactDto(
                    null, Provider3366.PHONE,
                    Provider3366.EMAIL,
                    null, null);
            Set<ConstraintViolation<ProviderContactDto>> violations = validator.validate(d);
            assertThat(violations)
                    .as("both names are optional — an all-empty name pair is not a violation")
                    .isEmpty();
        }
    }
}
