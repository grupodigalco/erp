package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OthersMapper (othersFields audit/notes/libre/fecalt/obsint)")
class OthersMapperTest {

    private static final int LIBRE1_MAX = 50;
    private static final int OBSINT_MAX = 1_048_576;

    // ====================================================================
    // toEntity — Customer aggregate → CustomerEntityOthersFields embeddable
    //
    // The method ALWAYS writes:
    //   ts       ← LocalDateTime.now()                       (audit stamp, refreshed per call)
    //   bloquear ← !customer.active()                        (active means NOT blocked; toDomain applies ! again)
    //   obs      ← customer.notes() != null ? notes : ""      (null notes collapse to "")
    //   libre1   ← truncate(customer.identification.tradeName().value(), 50)
    // And it writes CONDITIONALLY:
    //   fecalt   ← customer.registrationDate().dateTime().value() (if not null)
    //   obsint   ← truncate(serialize(billingAddress, contact, identification), 1048576)
    //              (only when billingAddress != null)
    // ====================================================================

    @Nested
    @DisplayName("toEntity: stamp ts at every apply (audit)")
    class ToEntityTs {

        @Test
        @DisplayName("ts sits between the before/after captures — mapper-stamped (not constructor default)")
        void toEntity_sets_ts_to_localDateTime_now() throws Exception {
            CustomerEntity entity = new CustomerEntity();
            // 5 ms gap so a stamp on the correct monotonic clock is
            // distinguishable from the constructor default that lives
            // before the gap.
            Thread.sleep(5);
            LocalDateTime preApply = LocalDateTime.now();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().build());

            LocalDateTime postApply = LocalDateTime.now();

            assertThat(entity.getOthersFields().getTs())
                    .as("toEntity must stamp ts freshly on every call (>= preApply, <= postApply)")
                    .isAfterOrEqualTo(preApply)
                    .isBeforeOrEqualTo(postApply)
                    .isAfter(preApply.minus(5, ChronoUnit.MILLIS));
        }

        @Test
        @DisplayName("Two consecutive applies on fresh entities produce strictly increasing ts (refresh on every call)")
        void toEntity_two_consecutive_applies_produce_increasing_ts() throws Exception {
            CustomerEntity first = new CustomerEntity();
            CustomerEntity second = new CustomerEntity();
            Customer input = CustomerMother.aValidCustomer().build();

            OthersMapper.toEntity(first, input);
            Thread.sleep(5);
            OthersMapper.toEntity(second, input);

            LocalDateTime firstTs = first.getOthersFields().getTs();
            LocalDateTime secondTs = second.getOthersFields().getTs();

            assertThat(secondTs)
                    .as("each toEntity must stamp ts freshly — second stamp strictly after the first")
                    .isAfter(firstTs);
        }
    }

    @Nested
    @DisplayName("toEntity: bloquear ← !customer.active() (BLOQUEAR is the negated active flag)")
    class ToEntityBloquear {

        @Test
        @DisplayName("active=true → BLOQUEAR=false (active customer is NOT blocked)")
        void toEntity_active_true_means_not_blocked() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withActive(true).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("active=true → BLOQUEAR=false; toDomain negates back with !isBloquear()")
                    .isFalse();
        }

        @Test
        @DisplayName("active=false → BLOQUEAR=true (inactive customer IS blocked)")
        void toEntity_active_false_means_blocked() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withActive(false).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("active=false → BLOQUEAR=true; toDomain negates back with !isBloquear()")
                    .isTrue();
        }
    }

    @Nested
    @DisplayName("toEntity: obs ← customer.notes() (null-safe collapse to \"\")")
    class ToEntityObs {

        @Test
        @DisplayName("notes present → obs stores the verbatim content (DDL varchar(MAX))")
        void toEntity_obs_persists_customer_notes_verbatim() {
            CustomerEntity entity = new CustomerEntity();
            String notes = "Cliente VIP, contactar por la mañana";

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withNotes(notes).build());

            assertThat(entity.getOthersFields().getObs())
                    .as("obs mirrors customer.notes() verbatim when the VO has content")
                    .isEqualTo(notes);
        }

        @Test
        @DisplayName("notes null → obs stores empty string (DDL NOT NULL, never null on the wire)")
        void toEntity_obs_collapses_null_notes_to_empty_string() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withNotes(null).build());

            assertThat(entity.getOthersFields().getObs())
                    .as("a null notes must collapse to '' on the write path — DDL NOT NULL contract")
                    .isEqualTo("");
        }
    }

    @Nested
    @DisplayName("toEntity: libre1 ← truncate(tradeName, 50)")
    class ToEntityLibre1 {

        @Test
        @DisplayName("tradeName at 50 chars → libre1 verbatim (boundary, no truncation)")
        void toEntity_libre1_at_50_chars_not_truncated() {
            String tradeName = "Z".repeat(LIBRE1_MAX);
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withTradeName(tradeName).build());

            assertThat(entity.getOthersFields().getLibre1())
                    .as("tradeName exactly at the DDL cap of 50 must NOT be truncated")
                    .isEqualTo(tradeName);
        }

        @Test
        @DisplayName("tradeName > 50 chars → libre1 truncated to exactly 50 chars (DDL varchar(50))")
        void toEntity_libre1_mirrors_truncated_tradeName() {
            String longTradeName = "Asociación Para La Prevención Del Cancer de Mama en Mujeres";
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withTradeName(longTradeName).build());

            assertThat(entity.getOthersFields().getLibre1())
                    .as("tradeName above 50 chars must be truncated to varchar(50) on libre1")
                    .hasSize(LIBRE1_MAX)
                    .isEqualTo(longTradeName.substring(0, LIBRE1_MAX));
        }
    }

    @Nested
    @DisplayName("toEntity: fecalt ← customer.registrationDate().dateTime() (when present)")
    class ToEntityFecalt {

        @Test
        @DisplayName("registrationDate present → fecalt stores the exact LocalDateTime value")
        void toEntity_fecalt_persists_registrationDate_when_present() {
            LocalDateTime moment = LocalDateTime.of(2024, 6, 15, 9, 30);
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withRegistrationDate(moment).build());

            assertThat(entity.getOthersFields().getFecalt())
                    .as("fecalt must mirror customer.registrationDate().dateTime().value() when present")
                    .isEqualTo(moment);
        }
    }

    @Nested
    @DisplayName("toEntity: obsint ← JSON serialize(billingAddress, contact, identification) when billingAddress present")
    class ToEntityObsint {

        @Test
        @DisplayName("billingAddress present → obsint stores the JSON of billingAddress/contact/identification (legacy order)")
        void toEntity_obsint_serialized_only_when_billingAddress_present() throws Exception {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().build());

            String obsint = entity.getOthersFields().getObsint();
            assertThat(obsint)
                    .as("obsint must be non-empty when billingAddress is present")
                    .isNotEmpty();

            Map<String, String> json = new ObjectMapper().readValue(obsint, LinkedHashMap.class);

            // Legacy 11-key order, mirrored from the monolithic test's
            // ApplyOthersFieldsObsint contract.
            assertThat(new java.util.ArrayList<>(json.keySet()))
                    .containsExactly(
                            "fullname", "company", "nif", "address", "city", "postcode",
                            "state", "country", "iso", "email", "phone");
        }

        @Test
        @DisplayName("billingAddress null → obsint is NOT touched (stays on the entity default '')")
        void toEntity_obsint_untouched_when_billingAddress_null() throws Exception {
            // Customer.create() does not require billingAddress (only the
            // 4 mandatory ones), so we can construct an aggregate with
            // address == null and confirm obsint is not written.
            CustomerEntity entity = new CustomerEntity();
            String preApply = entity.getOthersFields().getObsint();
            assertThat(preApply).isEqualTo("");

            Customer withoutAddress = CustomerMother.aValidCustomer().build();
            // We can't null billingAddress post-create (immutable), so
            // we build via the bypass constructor used by the monolithic
            // test in ApplyOthersFieldsObsint.obsintNullAddress.
            Customer input = Customer.create(
                    withoutAddress.identification(),
                    withoutAddress.commercial(),
                    withoutAddress.paymentMethod(),
                    null,                          // billingAddress == null
                    withoutAddress.contact(),
                    withoutAddress.registrationDate(),
                    withoutAddress.notes(),
                    withoutAddress.active());

            OthersMapper.toEntity(entity, input);

            assertThat(entity.getOthersFields().getObsint())
                    .as("obsint must NOT be written when billingAddress is null — stays at entity default ''")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("contact null with billingAddress present → obsint carries empty fullname/email/phone but the rest stays")
        void toEntity_obsint_serializes_contact_null_with_empty_fullname_email_phone() throws Exception {
            CustomerEntity entity = new CustomerEntity();

            Customer withoutContact = Customer.create(
                    CustomerMother.aValidCustomer().build().identification(),
                    CustomerMother.aValidCustomer().build().commercial(),
                    CustomerMother.aValidCustomer().build().paymentMethod(),
                    CustomerMother.aValidCustomer().build().billingAddress(),
                    null,                          // contact == null
                    CustomerMother.aValidCustomer().build().registrationDate(),
                    null,
                    true);

            OthersMapper.toEntity(entity, withoutContact);

            Map<String, String> json = new ObjectMapper().readValue(
                    entity.getOthersFields().getObsint(), LinkedHashMap.class);

            assertThat(json.get("fullname"))
                    .as("obsint.fullname is empty when contact is null")
                    .isEmpty();
            assertThat(json.get("email"))
                    .as("obsint.email is empty when contact is null")
                    .isEmpty();
            assertThat(json.get("phone"))
                    .as("obsint.phone is empty when contact is null")
                    .isEmpty();
            assertThat(json.get("company"))
                    .as("obsint.company is unchanged (independent of contact)")
                    .isEqualTo("EMPRESA TEST S.L.");
            assertThat(json.get("iso"))
                    .as("obsint.iso is unchanged (independent of contact)")
                    .isEqualTo("ES");
        }

        @Test
        @DisplayName("contact present but with absent VOs → obsint carries empty fullname/email/phone (no NPE)")
        void toEntity_obsint_serializes_contact_with_absent_vos_as_empty_strings() throws Exception {
            CustomerEntity entity = new CustomerEntity();

            Customer valid = CustomerMother.aValidCustomer().build();
            Customer input = Customer.create(
                    valid.identification(),
                    valid.commercial(),
                    valid.paymentMethod(),
                    valid.billingAddress(),
                    new Contact(null, null, null, null),   // contact present, VOs absent
                    valid.registrationDate(),
                    valid.notes(),
                    valid.active());

            OthersMapper.toEntity(entity, input);

            Map<String, String> json = new ObjectMapper().readValue(
                    entity.getOthersFields().getObsint(), LinkedHashMap.class);

            assertThat(json.get("fullname"))
                    .as("obsint.fullname is empty when the contact name VOs are absent")
                    .isEmpty();
            assertThat(json.get("email"))
                    .as("obsint.email is empty when the email VO is absent")
                    .isEmpty();
            assertThat(json.get("phone"))
                    .as("obsint.phone is empty when the phone VO is absent")
                    .isEmpty();
            assertThat(json.get("company"))
                    .as("obsint.company is unchanged (independent of contact)")
                    .isEqualTo("EMPRESA TEST S.L.");
        }

        @Test
        @DisplayName("obsint larger than 1 048 576 chars → truncated to OBSINT_MAX (varchar(MAX) cap)")
        void toEntity_obsint_truncated_at_OBSINT_MAX() {
            // Force a legalName enormous enough to push obsint past the cap.
            String legalNameEnorme = "X".repeat(800_000);
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, CustomerMother.aValidCustomer().withLegalName(legalNameEnorme).build());

            assertThat(entity.getOthersFields().getObsint().length())
                    .as("obsint must be capped at OBSINT_MAX = 1 048 576 chars (varchar(MAX) DDL)")
                    .isLessThanOrEqualTo(OBSINT_MAX);
        }
    }

    // ====================================================================
    // resolveRegistrationDate — bypass canonical (ADR-007)
    //
    // The read path does NOT re-validate the date. RegistrationDate.of() rejects
    // future timestamps; the bypass route `new RegistrationDate(dateTime)`
    // tolerates them — legacy data / generated by SQL Server triggers with a
    // time-zone offset must not break the read path.
    // ====================================================================

    @Nested
    @DisplayName("resolveRegistrationDate: fecalt → RegistrationDate (bypass canonical)")
    class ResolveRegistrationDate {

        @Test
        @DisplayName("fecalt persisted on the entity projects into customer.registrationDate().dateTime().value()")
        void resolveRegistrationDate_persists_fecalt_into_dateTime_value() {
            LocalDateTime stored = LocalDateTime.of(2024, 6, 15, 9, 30);
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700201)
                    .withFecalt(stored)
                    .build();

            RegistrationDate registrationDate = OthersMapper.resolveRegistrationDate(entity.getOthersFields());

            assertThat(registrationDate)
                    .as("resolveRegistrationDate must return a non-null VO when fecalt is set")
                    .isNotNull();
            assertThat(registrationDate.dateTime().value())
                    .as("the VO carries the persisted fecalt verbatim (no validation re-run)")
                    .isEqualTo(stored);
        }

        @Test
        @DisplayName("Future fecalt survives the read path (bypass canonical — RegistrationDate.of would reject)")
        void resolveRegistrationDate_bypass_canonical_preserves_future_timestamps() {
            // Force a fecalt 50 years in the future. RegistrationDate.of(...)
            // would throw InvalidRegistrationDateException; the bypass
            // canonical `new RegistrationDate(...)` does not.
            LocalDateTime future = LocalDateTime.now().plusYears(50);
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700202)
                    .withFecalt(future)
                    .build();

            RegistrationDate registrationDate = OthersMapper.resolveRegistrationDate(entity.getOthersFields());

            assertThat(registrationDate.dateTime().value())
                    .as("read path tolerates a future fecalt — only RegistrationDate.of() rejects future timestamps")
                    .isEqualTo(future);
        }
    }

    // ====================================================================
    // resolveNotes — obs → customer.notes() (null/blank/whitespace collapse to null)
    //
    // The read path derives notes from the value persisted in OBS. A blank OBS
    // (DDL default, never written) collapses to null — unlike the
    // apply path, which writes "" for null notes. The branch uses isBlank() —
    // whitespace-only also collapses.
    // ====================================================================

    @Nested
    @DisplayName("resolveNotes: obs → notes (blank/null/whitespace collapse to null)")
    class ResolveNotes {

        @Test
        @DisplayName("OBS with content projects verbatim into notes")
        void resolveNotes_obs_with_content_projects_to_notes() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700301)
                    .withObs("Cliente VIP, contactar por la mañana")
                    .build();

            assertThat(OthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("OBS content must project into notes verbatim")
                    .isEqualTo("Cliente VIP, contactar por la mañana");
        }

        @Test
        @DisplayName("OBS blank ('') collapses to null (DDL default / never written)")
        void resolveNotes_blank_obs_collapses_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700302)
                    .withObs("")
                    .build();

            assertThat(OthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("A blank OBS must NOT surface as '' — collapse to null on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("OBS whitespace-only ('   ') collapses to null (treat as 'no notes')")
        void resolveNotes_whitespace_obs_collapses_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700303)
                    .withObs("   ")
                    .build();

            assertThat(OthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("Whitespace-only OBS must collapse to null — isBlank() is the trigger")
                    .isNull();
        }

        @Test
        @DisplayName("OBS null collapses to null (defensive)")
        void resolveNotes_null_obs_collapses_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(1700304)
                    .withObs(null)
                    .build();

            assertThat(OthersMapper.resolveNotes(entity.getOthersFields()))
                    .as("A null OBS must collapse to null — no NPE on the read path")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Customer instances come from CustomerMother.aValidCustomer() (testutil/).
    // --------------------------------------------------------------------
}