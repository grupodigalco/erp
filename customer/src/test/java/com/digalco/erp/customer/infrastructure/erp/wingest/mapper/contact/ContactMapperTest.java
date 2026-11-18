package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.ColumnResolvers;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ContactMapper (tel1 localNumber + email/percon truncation + toDomain reconstruction)")
class ContactMapperTest {

    private static final int EMAIL_MAX = ContactMapper.EMAIL_MAX;
    private static final int PERCON_MAX = ContactMapper.PERCON_MAX;

    @Test
    @DisplayName("The module owns its own column caps — percon is varchar(50) here and cif is varchar(20)")
    void module_owns_the_column_caps() {
        assertThat(ContactMapper.PERCON_MAX)
                .as("PERCON is varchar(50) in the customer table — the cap lives in the owning module")
                .isEqualTo(50);
        assertThat(ContactMapper.EMAIL_MAX).isEqualTo(100);
        assertThat(ContactMapper.TEL1_MAX).isEqualTo(20);
        assertThat(ColumnResolvers.CIF_MAX)
                .as("CIF is varchar(20) in the customer table — the cap lives in the owning module")
                .isEqualTo(20);
    }

    // ====================================================================
    // toEntity — Contact VO → Wingest contact columns
    //
    // The method composes:
    //   - tel1   ← contact.phone().localNumber()           (prefix discarded)
    //   - email  ← MappingUtils.truncate(contact.email(), EMAIL_MAX=100)
    //   - percon ← ContactColumnTranslator.format(...) with PERCON_MAX=50
    // contact == null is a no-op (no NPE, no silent write).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: Contact → Wingest contact columns")
    class ToEntity {

        @Test
        @DisplayName("tel1 contains only the local subscriberNumber — no '+34' international prefix")
        void toEntity_tel1_is_localNumber_without_international_prefix() {
            PhoneNumber phone = PhoneNumber.create("+34", "981123456");
            Contact contact = Contact.create(
                    phone,
                    Email.create("user@example.com"),
                    ContactPersonFirstName.create("Juan"),
                    new ContactPersonLastName("Pérez"));

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel1())
                    .as("tel1 carries only the local subscriberNumber — the '+34' prefix is dropped (transport overflow safeguard)")
                    .isEqualTo("981123456")
                    .doesNotContain("+34")
                    .doesNotContain("34 ");
        }

        @Test
        @DisplayName("email > 100 chars → truncated to exactly 100 chars (DDL varchar(100) cap)")
        void toEntity_email_truncated_to_100_chars() {
            String longEmail = "a".repeat(EMAIL_MAX + 5) + "@x.io";
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create(longEmail),
                    ContactPersonFirstName.create("Juan"),
                    new ContactPersonLastName("Pérez"));

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getEmail())
                    .as("email is a DERIVED field — silently truncated to varchar(100)")
                    .hasSize(EMAIL_MAX)
                    .isEqualTo(longEmail.substring(0, EMAIL_MAX));
        }

        @Test
        @DisplayName("first + ' ' + last > 50 chars → percon composed by the shared ContactColumnTranslator, then truncated to exactly 50 chars (PERCON_MAX)")
        void toEntity_percon_composed_and_truncated_to_50_chars() {
            String longFirst = "a".repeat(60);
            String last = "b";
            String composed = longFirst + " " + last;
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    new ContactPersonFirstName(longFirst),
                    new ContactPersonLastName(last));

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("percon is the concat of firstName + ' ' + lastName, then truncated to varchar(50)")
                    .hasSize(PERCON_MAX)
                    .isEqualTo(composed.substring(0, PERCON_MAX));
        }

        @Test
        @DisplayName("contact == null is a no-op: tel1/email/percon stay at the entity defaults (no NPE, no silent overwrite)")
        void toEntity_null_contact_is_a_noop() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100301)
                    .withTel1("PRE-EXISTING-TEL")
                    .withEmail("pre-existing@example.com")
                    .withPercon("PRE-EXISTING PERCON")
                    .build();

            ContactMapper.toEntity(entity, null);

            assertThat(entity.getContact().getTel1())
                    .as("tel1 must stay untouched when contact is null")
                    .isEqualTo("PRE-EXISTING-TEL");
            assertThat(entity.getContact().getEmail())
                    .as("email must stay untouched when contact is null")
                    .isEqualTo("pre-existing@example.com");
            assertThat(entity.getContact().getPercon())
                    .as("percon must stay untouched when contact is null")
                    .isEqualTo("PRE-EXISTING PERCON");
        }

        @Test
        @DisplayName("only a last name → percon carries that last name (the surname is never dropped)")
        void toEntity_percon_carries_the_last_name_when_only_the_last_name_is_present() {
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    ContactPersonLastName.create("Pérez"));

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("a contact with only a last name must persist that last name")
                    .isEqualTo("Pérez");
        }

        @Test
        @DisplayName("no names at all → percon is '' (the DDL default of the NOT NULL column)")
        void toEntity_percon_is_empty_when_there_are_no_names() {
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    null);

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("no name at all → the NOT NULL PERCON column keeps its DDL default ''")
                    .isEmpty();
        }

        @Test
        @DisplayName("Contact with absent VOs → the NOT NULL columns keep the DDL default '' (no NPE, no null)")
        void toEntity_absent_vos_write_empty_columns() {
            Contact contact = new Contact(null, null, null, null);

            CustomerEntity entity = new CustomerEntity();
            ContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel1())
                    .as("an absent phone is written as '' — TEL1 is NOT NULL in the Wingest DDL")
                    .isEmpty();
            assertThat(entity.getContact().getEmail())
                    .as("an absent email is written as '' — EMAIL is NOT NULL in the Wingest DDL")
                    .isEmpty();
            assertThat(entity.getContact().getPercon())
                    .as("an absent contact name is written as '' — PERCON is NOT NULL in the Wingest DDL")
                    .isEmpty();
        }
    }

    // ====================================================================
    // toDomain — Wingest contact columns → Contact
    //
    // A null or blank column is ABSENCE: MappingUtils.valueObjectOrNull
    // returns null and no VO is built (never a VO with "").
    // PERCON is a one-way concatenation of first+last — Wingest is NOT the
    // source of truth, so the read path:
    //   - Leaves the whole string as contactPersonFirstName
    //   - Leaves contactPersonLastName as null (decomposition rejected)
    // The phone prefix always collapses to null (ADR-011 §3.1).
    // The construction uses the canonical bypass — legacy data that would fail the
    // Email.create regex still round-trips verbatim (ADR-007 §3.7).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: Wingest contact columns → Contact")
    class ToDomain {

        @Test
        @DisplayName("Full contact: firstName = PERCON (whole string), lastName = null")
        void toDomain_percon_lands_whole_on_firstName_lastName_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100401)
                    .withTel1("981123456")
                    .withEmail("contacto@empresa.es")
                    .withPercon("Juan Pérez")
                    .build();

            Contact contact = ContactMapper.toDomain(entity.getContact());

            assertThat(contact.contactPersonFirstName().value())
                    .as("PERCON is one-way concat — the whole string lands on firstName, no decomposition")
                    .isEqualTo("Juan Pérez");
            assertThat(contact.contactPersonLastName())
                    .as("lastName stays null on the read path — decomposition rejected (per user decision 2026-10-04)")
                    .isNull();
        }

        @Test
        @DisplayName("phone.prefix() is always null on the read path (ADR-011 §3.1 — bridge does NOT maintain a country-prefix map)")
        void toDomain_phone_prefix_always_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100402)
                    .withTel1("981123456")
                    .build();

            Contact contact = ContactMapper.toDomain(entity.getContact());

            assertThat(contact.phone().prefix())
                    .as("phone.prefix() must collapse to null on the read path — Wingest has no structured prefix column")
                    .isNull();
        }

        @Test
        @DisplayName("phone.localNumber() returns tel1 verbatim")
        void toDomain_phone_localNumber_tel1_verbatim() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100403)
                    .withTel1("981123456")
                    .build();

            Contact contact = ContactMapper.toDomain(entity.getContact());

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
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100404)
                    .withEmail("legacy-no-at-sign")
                    .build();

            Contact contact = ContactMapper.toDomain(entity.getContact());

            assertThat(contact.email().value())
                    .as("bypass canonical: even an email value that Email.create would reject round-trips verbatim")
                    .isEqualTo("legacy-no-at-sign");
        }

        @Test
        @DisplayName("Blank tel1/email/percon → the matching VO is null (absence), never a VO holding ''")
        void toDomain_blank_tel1_email_percon_yield_null_vos() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100405)
                    .withTel1("")
                    .withEmail("")
                    .withPercon("")
                    .build();

            Contact contact = ContactMapper.toDomain(entity.getContact());

            assertThat(contact.phone())
                    .as("blank tel1 is absence — no PhoneNumber VO is built (never a VO holding '')")
                    .isNull();
            assertThat(contact.email())
                    .as("blank email is absence — no Email VO is built (never a VO holding '')")
                    .isNull();
            assertThat(contact.contactPersonFirstName())
                    .as("blank percon is absence — no ContactPersonFirstName VO is built (never a VO holding '')")
                    .isNull();
            assertThat(contact.contactPersonLastName())
                    .as("lastName stays null on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("Null tel1/email/percon → the matching VO is null (absence)")
        void toDomain_null_tel1_email_percon_yield_null_vos() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8100406)
                    .build();
            entity.getContact().setTel1(null);
            entity.getContact().setEmail(null);
            entity.getContact().setPercon(null);

            Contact contact = ContactMapper.toDomain(entity.getContact());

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
}