package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderColumnResolvers;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderContactMapper (tel1 localNumber + tel2 always empty + email/percon truncation + bypass read path)")
class ProviderContactMapperTest {

    private static final int EMAIL_MAX = ProviderContactMapper.EMAIL_MAX;
    private static final int PERCON_MAX = ProviderContactMapper.PERCON_MAX;

    @Test
    @DisplayName("The module owns its own column caps — percon is varchar(100) here and cif is varchar(20)")
    void module_owns_the_column_caps() {
        assertThat(ProviderContactMapper.PERCON_MAX)
                .as("PERCON is varchar(100) in the provider table — the cap lives in the owning module")
                .isEqualTo(100);
        assertThat(ProviderContactMapper.EMAIL_MAX).isEqualTo(100);
        assertThat(ProviderContactMapper.TEL1_MAX).isEqualTo(20);
        assertThat(ProviderColumnResolvers.CIF_MAX)
                .as("CIF is varchar(20) in the provider table — the cap lives in the owning module")
                .isEqualTo(20);
    }

    // ====================================================================
    // toEntity — Contact VO → ProviderEntityContact
    //
    // The method composes:
    //   - tel1   ← contact.phone().localNumber()                       (prefix discarded)
    //   - tel2   ← ""                                                 (the provider has a single PhoneNumber; no tel2)
    //   - email  ← MappingUtils.truncate(contact.email(), EMAIL_MAX=100)
    //   - percon ← ContactColumnTranslator.format(...) with PERCON_MAX=100
    // contact == null is a no-op (no NPE, no silent write).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: Contact → Wingest contact columns")
    class ToEntity {

        @Test
        @DisplayName("tel1 contains only the local subscriberNumber — no '+34' international prefix")
        void toEntity_tel1_is_localNumber_without_international_prefix() {
            PhoneNumber phone = PhoneNumber.create("+34", "981123456");
            Contact contact = aContact(phone, "user@example.com", "Juan", "Pérez");

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel1())
                    .as("tel1 carries only the local subscriberNumber — the '+34' prefix is dropped (transport overflow safeguard)")
                    .isEqualTo("981123456")
                    .doesNotContain("+34")
                    .doesNotContain("34 ");
        }

        @Test
        @DisplayName("tel2 is always empty — provider has only one PhoneNumber (no tel2 domain source)")
        void toEntity_tel2_is_always_empty() {
            Contact contact = aContact(
                    PhoneNumber.create("+34", "981123456"),
                    "user@example.com", "Juan", "Pérez");

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel2())
                    .as("tel2 is always '' — provider has only one PhoneNumber; there is no contactPhone2 to project")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("tel2 stays at '' even when contact has a phone with a long local number (no NPE, no write)")
        void toEntity_tel2_stays_empty_with_long_localNumber() {
            Contact contact = aContact(
                    PhoneNumber.create("+34", "123456789012345"),
                    "user@example.com", "Juan", "Pérez");

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel2())
                    .as("tel2 stays at '' even when the contact's phone has a long localNumber — there is no second phone number to project")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("A phone without a country prefix writes tel1 verbatim (the real DE provider)")
        void toEntity_tel1_keeps_the_number_verbatim_when_there_is_no_prefix() {
            Contact contact = aContact(
                    PhoneNumber.create((String) null, Provider3366.PHONE),
                    Provider3366.EMAIL,
                    Provider3366.CONTACT_FIRST_NAME,
                    Provider3366.CONTACT_LAST_NAME);

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel1())
                    .as("the real Wingest phone has no prefix — TEL1 stores the number verbatim")
                    .isEqualTo(Provider3366.PHONE);
            assertThat(entity.getContact().getEmail()).isEqualTo(Provider3366.EMAIL);
            assertThat(entity.getContact().getPercon()).isEqualTo(Provider3366.CONTACT_PERSON);
        }

        @Test
        @DisplayName("email > 100 chars → truncated to exactly 100 chars (DDL varchar(100) cap)")
        void toEntity_email_truncated_to_100_chars() {
            String longEmail = "a".repeat(EMAIL_MAX + 5) + "@x.io";
            Contact contact = aContact(
                    PhoneNumber.create("+34", "981123456"),
                    longEmail, "Juan", "Pérez");

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getEmail())
                    .as("email is a DERIVED field — silently truncated to varchar(100)")
                    .hasSize(EMAIL_MAX)
                    .isEqualTo(longEmail.substring(0, EMAIL_MAX));
        }

        @Test
        @DisplayName("first + ' ' + last > 100 chars → percon composed by the shared ContactColumnTranslator, then truncated to exactly 100 chars (PERCON_MAX)")
        void toEntity_percon_composed_and_truncated_to_100_chars() {
            String longFirst = "a".repeat(110);
            String last = "b";
            String composed = longFirst + " " + last;
            Contact contact = aContact(
                    PhoneNumber.create("+34", "981123456"),
                    "user@example.com", longFirst, last);

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("percon is the concat of firstName + ' ' + lastName, then truncated to varchar(100) — DDL larger than customer's varchar(50)")
                    .hasSize(PERCON_MAX)
                    .isEqualTo(composed.substring(0, PERCON_MAX));
        }

        @Test
        @DisplayName("lastName null → percon is just the firstName (no trailing space)")
        void toEntity_percon_is_just_firstName_when_lastName_null() {
            Contact contact = new Contact(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    new ContactPersonFirstName("Juan"),
                    null);

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("a null lastName must not leave a trailing space — the formatter collapses it")
                    .isEqualTo("Juan");
        }

        @Test
        @DisplayName("only a last name → percon carries that last name (the surname is never dropped)")
        void toEntity_percon_carries_the_last_name_when_only_the_last_name_is_present() {
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    ContactPersonLastName.create("Samorey"));

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("a contact with only a last name must persist that last name")
                    .isEqualTo("Samorey");
        }

        @Test
        @DisplayName("no names at all → percon is '' (the DDL default of the NOT NULL column)")
        void toEntity_percon_is_empty_when_there_are_no_names() {
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    null);

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getPercon())
                    .as("no name at all → the NOT NULL PERCON column keeps its DDL default ''")
                    .isEmpty();
        }

        @Test
        @DisplayName("contact == null is a no-op: tel1/tel2/email/percon stay at the entity defaults (no NPE, no silent overwrite)")
        void toEntity_null_contact_is_a_noop() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1("PRE-EXISTING-TEL");
            entity.getContact().setTel2("PRE-EXISTING-TEL2");
            entity.getContact().setEmail("pre-existing@example.com");
            entity.getContact().setPercon("PRE-EXISTING PERCON");

            ProviderContactMapper.toEntity(entity, null);

            assertThat(entity.getContact().getTel1()).isEqualTo("PRE-EXISTING-TEL");
            assertThat(entity.getContact().getTel2()).isEqualTo("PRE-EXISTING-TEL2");
            assertThat(entity.getContact().getEmail()).isEqualTo("pre-existing@example.com");
            assertThat(entity.getContact().getPercon()).isEqualTo("PRE-EXISTING PERCON");
        }

        @Test
        @DisplayName("Contact with absent VOs → the NOT NULL columns keep the DDL default '' (no NPE, no null)")
        void toEntity_absent_vos_write_empty_columns() {
            Contact contact = new Contact(null, null, null, null);

            ProviderEntity entity = new ProviderEntity();
            ProviderContactMapper.toEntity(entity, contact);

            assertThat(entity.getContact().getTel1())
                    .as("an absent phone is written as '' — TEL1 is NOT NULL in the Wingest DDL")
                    .isEmpty();
            assertThat(entity.getContact().getTel2())
                    .as("tel2 stays '' — provider has only one PhoneNumber")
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
    // toDomain — read path: ProviderEntityContact → Contact
    //
    // A null or blank column is ABSENCE: MappingUtils.valueObjectOrNull
    // returns null and no VO is built (never a VO holding "").
    // PERCON is a one-way concatenation of first+last — Wingest is NOT the
    // source of truth, so the read path:
    //   - Keeps the whole string as contactPersonFirstName
    //   - Leaves contactPersonLastName null (decomposition rejected)
    // The phone prefix always collapses to null (ADR-011 §3.1).
    // Construction uses the canonical bypass — legacy data that would fail the
    // Email.create regex still round-trips verbatim (ADR-007 §3.7).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: Wingest contact columns → Contact")
    class ToDomain {

        @Test
        @DisplayName("Full contact: firstName = PERCON (whole string), lastName = null")
        void toDomain_percon_lands_whole_on_firstName_lastName_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1("981123456");
            entity.getContact().setTel2("");
            entity.getContact().setEmail("contacto@empresa.es");
            entity.getContact().setPercon("Juan Pérez");

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

            assertThat(contact.contactPersonFirstName().value())
                    .as("PERCON is one-way concat — the whole string lands on firstName, no decomposition")
                    .isEqualTo("Juan Pérez");
            assertThat(contact.contactPersonLastName())
                    .as("lastName stays null on the read path — decomposition rejected")
                    .isNull();
        }

        @Test
        @DisplayName("phone.prefix() is always null on the read path (ADR-011 §3.1 — bridge does NOT maintain a country-prefix map)")
        void toDomain_phone_prefix_always_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1("981123456");

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

            assertThat(contact.phone().prefix())
                    .as("phone.prefix() must collapse to null on the read path — Wingest has no structured prefix column")
                    .isNull();
        }

        @Test
        @DisplayName("phone.localNumber() returns tel1 verbatim")
        void toDomain_phone_localNumber_tel1_verbatim() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1("981123456");

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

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
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setEmail("legacy-no-at-sign");

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

            assertThat(contact.email().value())
                    .as("bypass canonical: even an email value that Email.create would reject round-trips verbatim")
                    .isEqualTo("legacy-no-at-sign");
        }

        @Test
        @DisplayName("Blank tel1/email/percon → the matching VO is null (absence), never a VO holding ''")
        void toDomain_blank_columns_yield_null_vos() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1("");
            entity.getContact().setTel2("");
            entity.getContact().setEmail("");
            entity.getContact().setPercon("");

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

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
        void toDomain_null_columns_yield_null_vos() {
            ProviderEntity entity = new ProviderEntity();
            entity.getContact().setTel1(null);
            entity.getContact().setTel2(null);
            entity.getContact().setEmail(null);
            entity.getContact().setPercon(null);

            Contact contact = ProviderContactMapper.toDomain(entity.getContact());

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

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static Contact aContact(PhoneNumber phone, String email, String first, String last) {
        return Contact.create(
                phone,
                Email.create(email),
                ContactPersonFirstName.create(first),
                new ContactPersonLastName(last));
    }
}
