package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ContactColumnTranslator (tel1/email/percon columns with caller-provided caps)")
class ContactColumnTranslatorTest {

    private static final int TEL1_MAX = 20;
    private static final int EMAIL_MAX = 100;
    private static final int PERCON_MAX = 50;

    @Nested
    @DisplayName("format: Contact → contact columns")
    class Format {

        @Test
        @DisplayName("tel1 contains only the local subscriberNumber — no '+34' international prefix")
        void format_tel1_is_local_number_without_international_prefix() {
            Contact contact = aContact("981123456", "user@example.com", "Juan", "Pérez");

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.tel1())
                    .as("tel1 carries only the local subscriberNumber — the '+34' prefix is dropped")
                    .isEqualTo("981123456")
                    .doesNotContain("+34")
                    .doesNotContain("34 ");
        }

        @Test
        @DisplayName("email longer than the cap → truncated to exactly the cap (derived field)")
        void format_email_truncated_to_the_cap() {
            String longEmail = "a".repeat(EMAIL_MAX + 5) + "@x.io";
            Contact contact = aContact("981123456", longEmail, "Juan", "Pérez");

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.email())
                    .as("email is a DERIVED field — silently truncated to the caller-provided cap")
                    .hasSize(EMAIL_MAX)
                    .isEqualTo(longEmail.substring(0, EMAIL_MAX));
        }

        @Test
        @DisplayName("first + ' ' + last longer than the cap → percon composed then truncated to exactly the cap")
        void format_percon_composed_and_truncated_to_the_cap() {
            String longFirst = "a".repeat(60);
            String last = "b";
            String composed = longFirst + " " + last;
            Contact contact = aContact("981123456", "user@example.com", longFirst, last);

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.percon())
                    .as("percon is the concat of firstName + ' ' + lastName, then truncated to the cap")
                    .hasSize(PERCON_MAX)
                    .isEqualTo(composed.substring(0, PERCON_MAX));
        }

        @Test
        @DisplayName("lastName null → percon is just the firstName (no trailing space)")
        void format_percon_is_just_first_name_when_last_name_null() {
            Contact contact = new Contact(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    new ContactPersonFirstName("Juan"),
                    null);

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.percon())
                    .as("a null lastName must not leave a trailing space — the formatter collapses it")
                    .isEqualTo("Juan");
        }

        @Test
        @DisplayName("only the last name present → percon carries the last name (the surname is never dropped)")
        void format_percon_carries_the_last_name_when_only_the_last_name_is_present() {
            Contact contact = new Contact(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    new ContactPersonLastName("Pérez"));

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.percon())
                    .as("a contact with only a last name must persist that last name")
                    .isEqualTo("Pérez");
        }

        @Test
        @DisplayName("both names absent → percon is '' (the DDL default of the NOT NULL column)")
        void format_percon_is_empty_when_both_names_are_absent() {
            Contact contact = new Contact(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    null);

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.percon())
                    .as("no name at all → the NOT NULL PERCON column keeps its DDL default ''")
                    .isEmpty();
        }

        @Test
        @DisplayName("Contact with absent VOs → the NOT NULL columns keep the DDL default ''")
        void format_absent_vos_write_empty_columns() {
            Contact contact = new Contact(null, null, null, null);

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.tel1()).as("an absent phone is written as ''").isEmpty();
            assertThat(columns.email()).as("an absent email is written as ''").isEmpty();
            assertThat(columns.percon()).as("an absent contact name is written as ''").isEmpty();
        }

        @Test
        @DisplayName("Each column honours its own cap — tel1, email and percon are truncated independently")
        void format_each_column_honours_its_own_cap() {
            // The phone VO caps the subscriber number at 15 chars, so tel1
            // never reaches its 20-char cap here — the point of this test is
            // that email (100) and percon (50) are truncated to THEIR OWN
            // caps and not to a single global one.
            Contact contact = aContact(
                    "9".repeat(15),
                    "e".repeat(120) + "@x.io",
                    "f".repeat(60),
                    "l".repeat(60));

            ContactColumnTranslator.Columns columns =
                    ContactColumnTranslator.format(contact, TEL1_MAX, EMAIL_MAX, PERCON_MAX);

            assertThat(columns.tel1())
                    .as("tel1 stays verbatim while the other columns are truncated")
                    .isEqualTo("9".repeat(15));
            assertThat(columns.email())
                    .as("email honours the email cap, not the percon one")
                    .hasSize(EMAIL_MAX);
            assertThat(columns.percon())
                    .as("percon honours the percon cap, not the email one")
                    .hasSize(PERCON_MAX);
        }
    }

    @Nested
    @DisplayName("toDomain: contact columns → Contact")
    class ToDomain {

        @Test
        @DisplayName("Full contact: firstName = PERCON (whole string), lastName = null")
        void toDomain_percon_lands_whole_on_first_name_last_name_null() {
            Contact contact = ContactColumnTranslator.toDomain("981123456", "contacto@empresa.es", "Juan Pérez");

            assertThat(contact.contactPersonFirstName().value())
                    .as("PERCON is one-way concat — the whole string lands on firstName, no decomposition")
                    .isEqualTo("Juan Pérez");
            assertThat(contact.contactPersonLastName())
                    .as("lastName stays null on the read path — decomposition rejected")
                    .isNull();
        }

        @Test
        @DisplayName("phone.prefix() is always null on the read path (ADR-011 §3.1)")
        void toDomain_phone_prefix_always_null() {
            Contact contact = ContactColumnTranslator.toDomain("981123456", null, null);

            assertThat(contact.phone().prefix())
                    .as("phone.prefix() must collapse to null on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("phone.localNumber() returns tel1 verbatim")
        void toDomain_phone_local_number_tel1_verbatim() {
            Contact contact = ContactColumnTranslator.toDomain("981123456", null, null);

            assertThat(contact.phone().localNumber())
                    .as("localNumber mirrors the tel1 column verbatim")
                    .isEqualTo("981123456");
        }

        @Test
        @DisplayName("email carries the persisted value verbatim via bypass canonical (legacy malformed values round-trip)")
        void toDomain_email_verbatim_via_bypass_canonical() {
            // 'legacy-no-at-sign' violates Email.create's regex but the read
            // path uses 'new Email(...)' (bypass canonical) so it lands
            // verbatim on the VO without throwing.
            Contact contact = ContactColumnTranslator.toDomain(null, "legacy-no-at-sign", null);

            assertThat(contact.email().value())
                    .as("bypass canonical: even an email value that Email.create would reject round-trips verbatim")
                    .isEqualTo("legacy-no-at-sign");
        }

        @Test
        @DisplayName("Blank tel1/email/percon → the matching VO is null (absence), never a VO holding ''")
        void toDomain_blank_columns_yield_null_vos() {
            Contact contact = ContactColumnTranslator.toDomain("", "", "");

            assertThat(contact.phone())
                    .as("blank tel1 is absence — no PhoneNumber VO is built")
                    .isNull();
            assertThat(contact.email())
                    .as("blank email is absence — no Email VO is built")
                    .isNull();
            assertThat(contact.contactPersonFirstName())
                    .as("blank percon is absence — no ContactPersonFirstName VO is built")
                    .isNull();
            assertThat(contact.contactPersonLastName())
                    .as("lastName stays null on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("Null tel1/email/percon → the matching VO is null (absence)")
        void toDomain_null_columns_yield_null_vos() {
            Contact contact = ContactColumnTranslator.toDomain(null, null, null);

            assertThat(contact.phone())
                    .as("null tel1 is absence — no PhoneNumber VO is built")
                    .isNull();
            assertThat(contact.email())
                    .as("null email is absence — no Email VO is built")
                    .isNull();
            assertThat(contact.contactPersonFirstName())
                    .as("null percon is absence — no ContactPersonFirstName VO is built")
                    .isNull();
        }
    }

    private static Contact aContact(String phone, String email, String first, String last) {
        return Contact.create(
                PhoneNumber.create("+34", phone),
                Email.create(email),
                ContactPersonFirstName.create(first),
                new ContactPersonLastName(last));
    }
}
