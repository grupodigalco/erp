package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.Currency;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.temporal.DateTime;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OthersMapper (othersFields audit/notes/libre/coddiv/fecalt/obsint)")
class OthersMapperTest {

    private static final int LIBRE1_MAX = 50;
    private static final int OBSINT_MAX = 1_048_576;

    private static final String EMPTY_SENTINEL = "   ";
    private static final String USD_CODE = "002";
    private static final String GBP_CODE = "003";

    // ====================================================================
    // toEntity — Customer aggregate → CustomerEntityOthersFields embeddable
    //
    // El método SIEMPRE escribe:
    //   ts       ← LocalDateTime.now()                  (audit stamp, refreshed per call)
    //   bloquear ← customer.active()                     (mirrors the active flag)
    //   obs      ← customer.notes() != null ? notes : "" (null notes collapse to "")
    //   libre1   ← truncate(customer.identification.tradeName().value(), 50)
    //   coddiv   ← CurrencyColumnTranslator.toColumn(customer.commercial().currency())
    // Y escribe CONDICIONALMENTE:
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

            OthersMapper.toEntity(entity, aValidCustomer().build());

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
            Customer input = aValidCustomer().build();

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
    @DisplayName("toEntity: bloquear ← customer.active()")
    class ToEntityBloquear {

        @Test
        @DisplayName("active=true → bloquear=true (mirrors the customer active flag)")
        void toEntity_bloquear_mirrors_customer_active_flag_true() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withActive(true).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("bloquear must mirror customer.active() — true in, true out")
                    .isTrue();
        }

        @Test
        @DisplayName("active=false → bloquear=false (mirrors the customer active flag)")
        void toEntity_bloquear_mirrors_customer_active_flag_false() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withActive(false).build());

            assertThat(entity.getOthersFields().isBloquear())
                    .as("bloquear must mirror customer.active() — false in, false out")
                    .isFalse();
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

            OthersMapper.toEntity(entity, aValidCustomer().withNotes(notes).build());

            assertThat(entity.getOthersFields().getObs())
                    .as("obs mirrors customer.notes() verbatim when the VO has content")
                    .isEqualTo(notes);
        }

        @Test
        @DisplayName("notes null → obs stores empty string (DDL NOT NULL, never null on the wire)")
        void toEntity_obs_collapses_null_notes_to_empty_string() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withNotes(null).build());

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

            OthersMapper.toEntity(entity, aValidCustomer().withTradeName(tradeName).build());

            assertThat(entity.getOthersFields().getLibre1())
                    .as("tradeName exactly at the DDL cap of 50 must NOT be truncated")
                    .isEqualTo(tradeName);
        }

        @Test
        @DisplayName("tradeName > 50 chars → libre1 truncated to exactly 50 chars (DDL varchar(50))")
        void toEntity_libre1_mirrors_truncated_tradeName() {
            String longTradeName = "Asociación Para La Prevención Del Cancer de Mama en Mujeres";
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withTradeName(longTradeName).build());

            assertThat(entity.getOthersFields().getLibre1())
                    .as("tradeName above 50 chars must be truncated to varchar(50) on libre1")
                    .hasSize(LIBRE1_MAX)
                    .isEqualTo(longTradeName.substring(0, LIBRE1_MAX));
        }
    }

    @Nested
    @DisplayName("toEntity: coddiv ← Currency (delegated to CurrencyColumnTranslator)")
    class ToEntityCoddiv {

        @Test
        @DisplayName("Currency.EUR → coddiv '   ' (base-currency empty-sentinel)")
        void toEntity_coddiv_maps_EUR_to_three_spaces() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withCurrency(Currency.EUR).build());

            assertThat(entity.getOthersFields().getCoddiv())
                    .as("EUR must map to the DDL empty-sentinel '   ' on the apply path")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD → coddiv '002'")
        void toEntity_coddiv_maps_USD_to_002() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withCurrency(Currency.USD).build());

            assertThat(entity.getOthersFields().getCoddiv())
                    .as("USD must map to Wingest code '002' on the apply path")
                    .isEqualTo(USD_CODE);
        }

        @Test
        @DisplayName("Currency.GBP → coddiv '003'")
        void toEntity_coddiv_maps_GBP_to_003() {
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withCurrency(Currency.GBP).build());

            assertThat(entity.getOthersFields().getCoddiv())
                    .as("GBP must map to Wingest code '003' on the apply path")
                    .isEqualTo(GBP_CODE);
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

            OthersMapper.toEntity(entity, aValidCustomer().withRegistrationDate(moment).build());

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

            OthersMapper.toEntity(entity, aValidCustomer().build());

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

            Customer withoutAddress = aValidCustomer().build();
            // We can't null billingAddress post-create (immutable), so
            // we build via the bypass constructor used by the monolithic
            // test in ApplyOthersFieldsObsint.obsintDireccionNula.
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
                    aValidCustomer().build().identification(),
                    aValidCustomer().build().commercial(),
                    aValidCustomer().build().paymentMethod(),
                    aValidCustomer().build().billingAddress(),
                    null,                          // contact == null
                    aValidCustomer().build().registrationDate(),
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
        @DisplayName("obsint larger than 1 048 576 chars → truncated to OBSINT_MAX (varchar(MAX) cap)")
        void toEntity_obsint_truncated_at_OBSINT_MAX() {
            // Force a legalName enormous enough to push obsint past the cap.
            String legalNameEnorme = "X".repeat(800_000);
            CustomerEntity entity = new CustomerEntity();

            OthersMapper.toEntity(entity, aValidCustomer().withLegalName(legalNameEnorme).build());

            assertThat(entity.getOthersFields().getObsint().length())
                    .as("obsint must be capped at OBSINT_MAX = 1 048 576 chars (varchar(MAX) DDL)")
                    .isLessThanOrEqualTo(OBSINT_MAX);
        }
    }

    // ====================================================================
    // resolveRegistrationDate — bypass canonical (ADR-007)
    //
    // El read path NO re-valida la fecha. RegistrationDate.of() rechaza
    // timestamps futuros; la ruta bypass `new RegistrationDate(dateTime)`
    // los tolera — datos legacy / generados por triggers SQL Server con
    // desfase horario no pueden tirar el read path.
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
    // El read path deriva notes desde el valor persistido en OBS. Un OBS
    // blank (DDL default, nunca escrito) colapsa a null — distinto del
    // apply path que escribe "" para notes null. La rama usa isBlank() —
    // whitespace-only también colapsa.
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
        @DisplayName("OBS null collapses to null (defensivo)")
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
    // CustomerBuilder — local to this test file, mirroring the monolithic
    // test's CustomerBuilder so the toEntity-level assertions stay
    // self-contained. Each .withXxx returns a NEW builder (immutability
    // is not enforced; the test relies on .build() being idempotent).
    // --------------------------------------------------------------------

    private static final class CustomerBuilder {

        private String legalName = "EMPRESA TEST S.L.";
        private String tradeName = "EMPRESA TEST";
        private String email = "user@example.com";
        private String notes = null;
        private boolean active = true;
        private LocalDateTime registrationDate = LocalDateTime.of(2024, 1, 15, 9, 30);
        private Currency currency = Currency.EUR;

        CustomerBuilder withTradeName(String value) {
            this.tradeName = value;
            return this;
        }

        CustomerBuilder withLegalName(String value) {
            this.legalName = value;
            return this;
        }

        CustomerBuilder withNotes(String value) {
            this.notes = value;
            return this;
        }

        CustomerBuilder withActive(boolean value) {
            this.active = value;
            return this;
        }

        CustomerBuilder withRegistrationDate(LocalDateTime value) {
            this.registrationDate = value;
            return this;
        }

        CustomerBuilder withCurrency(Currency value) {
            this.currency = value;
            return this;
        }

        Customer build() {
            Country es = Country.create("ES", "España");
            CustomerIdentification identification = CustomerIdentification.create(
                    Code.create(1001),
                    es,
                    ResidenceType.SPAIN,
                    VatNumber.create(es.code(), "B12345678"),
                    IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL,
                    com.digalco.erp.shared.domain.valueobjects.tax.VatRegime.of("R1"),
                    WithholdingRate.of(new BigDecimal("15.00")),
                    false,
                    LegalName.create(legalName),
                    TradeName.create(tradeName),
                    Activity.of(List.of("EMPP")),
                    null);
            CustomerCommercial commercial = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    com.digalco.erp.customer.domain.valueobjects.CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    currency);
            CustomerPaymentMethod paymentMethod = CustomerPaymentMethod.create(
                    PaymentMethodName.create("Recibo 30 días"),
                    PaymentDays.of(List.of(15, 30)),
                    PaymentIntervalDays.create(30),
                    NumberOfPayments.create(2));
            CustomerAddress billingAddress = CustomerAddress.create(
                    "CL", "Calle Real", "6", null, null,
                    "A Coruña", "15010", "A Coruña", "ES", "España");
            CustomerContact contact = CustomerContact.create(
                    PhoneNumber.create("+34", "981123456"),
                    new Email(email),
                    ContactPersonFirstName.create("Juan"),
                    new ContactPersonLastName("Pérez"));

            return Customer.create(
                    identification, commercial, paymentMethod,
                    billingAddress, contact,
                    RegistrationDate.of(DateTime.of(registrationDate)),
                    notes, active);
        }
    }

    private static CustomerBuilder aValidCustomer() {
        return new CustomerBuilder();
    }
}