package com.digalco.erp.shared.application.mapper;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.InvalidEmailException;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ContactDtoMapper (the single owner of the wire → domain contact normalization)")
class ContactDtoMapperTest {

    private static final String PHONE = "981123456";
    private static final String EMAIL = "user@example.com";

    @Nested
    @DisplayName("name normalization")
    class NameNormalization {

        @ParameterizedTest(name = "placeholder ({0}) → absent name")
        @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
        @DisplayName("a placeholder first name is absence — no VO is built")
        void placeholderFirstName_isAbsence(String raw) {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, raw, "Pérez");

            assertThat(contact.contactPersonFirstName())
                    .as("a placeholder first name means 'not provided' — the VO is absent")
                    .isNull();
            assertThat(contact.contactPersonLastName()).isEqualTo(
                    ContactPersonLastName.create("Pérez"));
        }

        @ParameterizedTest(name = "placeholder ({0}) → absent last name")
        @ValueSource(strings = {"", "   ", ".", "-", " . ", " - "})
        @DisplayName("a placeholder last name is absence — no VO is built")
        void placeholderLastName_isAbsence(String raw) {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, "Juan", raw);

            assertThat(contact.contactPersonLastName())
                    .as("a placeholder last name means 'not provided' — the VO is absent")
                    .isNull();
            assertThat(contact.contactPersonFirstName()).isEqualTo(
                    ContactPersonFirstName.create("Juan"));
        }

        @Test
        @DisplayName("null first and last names → both names absent")
        void nullNames_areAbsence() {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, null, null);

            assertThat(contact.contactPersonFirstName()).isNull();
            assertThat(contact.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("a real name is trimmed — the mapper owns the trim (ADR-007 §3.2)")
        void realName_isTrimmed() {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, "  Juan  ", "  Pérez ");

            assertThat(contact.contactPersonFirstName().value()).isEqualTo("Juan");
            assertThat(contact.contactPersonLastName().value()).isEqualTo("Pérez");
        }

        @Test
        @DisplayName("only the first name is present")
        void onlyFirstName() {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, "Juan", null);

            assertThat(contact.contactPersonFirstName().value()).isEqualTo("Juan");
            assertThat(contact.contactPersonLastName()).isNull();
        }

        @Test
        @DisplayName("only the last name is present")
        void onlyLastName() {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, EMAIL, null, "Pérez");

            assertThat(contact.contactPersonFirstName()).isNull();
            assertThat(contact.contactPersonLastName().value()).isEqualTo("Pérez");
        }
    }

    @Nested
    @DisplayName("phone and email")
    class PhoneAndEmail {

        @Test
        @DisplayName("a blank phone number yields an absent phone")
        void blankPhone_isAbsent() {
            Contact contact = ContactDtoMapper.toDomain("+34", "   ", EMAIL, "Juan", "Pérez");

            assertThat(contact.phone())
                    .as("a blank phone number is absence — no PhoneNumber VO is built")
                    .isNull();
        }

        @Test
        @DisplayName("a null phone number yields an absent phone")
        void nullPhone_isAbsent() {
            Contact contact = ContactDtoMapper.toDomain(null, null, EMAIL, "Juan", "Pérez");

            assertThat(contact.phone()).isNull();
        }

        @Test
        @DisplayName("a blank email yields an absent email")
        void blankEmail_isAbsent() {
            Contact contact = ContactDtoMapper.toDomain(null, PHONE, "  ", "Juan", "Pérez");

            assertThat(contact.email())
                    .as("a blank email is absence — no Email VO is built")
                    .isNull();
        }

        @Test
        @DisplayName("a malformed email still fails with InvalidEmailException — absence is relaxed, the format is not")
        void malformedEmail_rejected() {
            assertThatThrownBy(() -> ContactDtoMapper.toDomain(null, PHONE, "not-an-email", "Juan", "Pérez"))
                    .isInstanceOf(InvalidEmailException.class);
        }

        @Test
        @DisplayName("the phone prefix is carried verbatim and the subscriber number is not trimmed")
        void phoneCarriedVerbatim() {
            Contact contact = ContactDtoMapper.toDomain("+34", PHONE, EMAIL, "Juan", "Pérez");

            assertThat(contact.phone().prefix().value()).isEqualTo("+34");
            assertThat(contact.phone().subscriberNumber()).isEqualTo(PHONE);
        }
    }

    @Nested
    @DisplayName("no contact at all")
    class NoContact {

        @Test
        @DisplayName("all four components absent → toDomain returns null (no contact)")
        void allAbsent_returnsNull() {
            assertThat(ContactDtoMapper.toDomain(null, null, null, null, null)).isNull();
        }

        @Test
        @DisplayName("all four components placeholders → toDomain returns null (no contact)")
        void allPlaceholders_returnsNull() {
            assertThat(ContactDtoMapper.toDomain(null, "  ", "  ", ".", "-")).isNull();
        }
    }
}
