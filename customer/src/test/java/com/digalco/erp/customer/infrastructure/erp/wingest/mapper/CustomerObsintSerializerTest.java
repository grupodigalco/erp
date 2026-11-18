package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.name.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.contact.Email;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.contact.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerObsintSerializer (obsint JSON payload: 11 keys in legacy order)")
class CustomerObsintSerializerTest {

    // ====================================================================
    // serialize(address, contact, identification)
    //
    // The payload is the JSON blob that goes into the Wingest `obsint`
    // (varchar(MAX)) column. The key order is legacy and CANNOT change
    // without breaking the downstream integrator contract:
    //
    //   fullname, company, nif, address, city, postcode, state,
    //   country, iso, email, phone
    //
    // For each key:
    //   - contact null  → fullname/email/phone collapse to "" (the rest are kept)
    //   - country       → ALWAYS address.country().name() from the Datom domain (not the projection)
    //   - phone         → ALWAYS PhoneNumber.localNumber() (prefix discarded)
    //   - address       → shared AddressFormatter.formatStreet(...) over the sub-VOs
    //   - city/postcode → address.city().value() / postalCode().value() verbatim
    //   - state         → address.province().value()  (domain province, not the projection)
    //   - iso           → address.country().code().value()
    //   - company/nif   → identification.legalName().value() / vatNumber().value()
    //   - fullname      → shared ContactNameFormatter.format(first, last) — both → "first last",
    //                      only first → "first", only last → "last", none/blank → ""
    // ====================================================================

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final CustomerObsintSerializer serializer = new CustomerObsintSerializer();

    @Nested
    @DisplayName("legacy key order (fullname, company, nif, address, city, postcode, state, country, iso, email, phone)")
    class KeyOrder {

        @Test
        @DisplayName("Full payload → 11 keys in legacy order with domain values")
        void serialize_full_payload_produces_json_with_legacy_key_order() throws Exception {
            Address address = aFullAddress();
            Contact contact = aFullContact();
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, contact, identification);

            // We parse with the same JsonMapper the serializer uses: ObjectNode
            // preserves the insertion order, so iterating .properties() yields the
            // keys in the legacy order of the contract.
            JsonNode root = MAPPER.readTree(json);
            List<String> keys = new ArrayList<>();
            for (Map.Entry<String, JsonNode> entry : root.properties()) {
                keys.add(entry.getKey());
            }

            assertThat(keys)
                    .as("obsint JSON key order is legacy and contractually frozen — downstream integrators parse by position")
                    .containsExactly(
                            "fullname", "company", "nif", "address", "city", "postcode",
                            "state", "country", "iso", "email", "phone");
        }
    }

    @Nested
    @DisplayName("null contact — defensive branches of the serializer")
    class NullContact {

        @Test
        @DisplayName("contact == null → fullname / email / phone collapse to '' (no NPE); the rest of the payload is kept")
        void serialize_null_contact_renders_personal_fields_as_empty_strings() throws Exception {
            Address address = aFullAddress();
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, null, identification);

            JsonNode root = MAPPER.readTree(json);
            assertThat(root.get("fullname").asString())
                    .as("contact null branch: fullname must collapse to '' (never null, never 'null')")
                    .isEmpty();
            assertThat(root.get("email").asString())
                    .as("contact null branch: email must collapse to '' (never null)")
                    .isEmpty();
            assertThat(root.get("phone").asString())
                    .as("contact null branch: phone must collapse to '' (never null)")
                    .isEmpty();

            // Sanity: the rest of the payload still reflects the domain.
            assertThat(root.get("company").asString()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(root.get("city").asString()).isEqualTo("Madrid");
            assertThat(root.get("country").asString()).isEqualTo("España");
            assertThat(root.get("iso").asString()).isEqualTo("ES");
        }
    }

    @Nested
    @DisplayName("phone / country sources (ADR-011 §5 + carrier decision)")
    class DomainSources {

        @Test
        @DisplayName("phone uses PhoneNumber.localNumber() — the international prefix '+34' is dropped")
        void serialize_phone_field_uses_localNumber_without_international_prefix() throws Exception {
            Address address = aFullAddress();
            // Contact with an explicit international prefix — the serializer must
            // emit ONLY the subscriberNumber (981123456), NOT "+34981123456" nor
            // "+34 981123456".
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    ContactPersonFirstName.create("Juan"),
                    ContactPersonLastName.create("Pérez"));
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, contact, identification);
            JsonNode root = MAPPER.readTree(json);

            assertThat(root.get("phone").asString())
                    .as("phone MUST be the local subscriberNumber only — the '+34' prefix is dropped to avoid DDL overflow with carriers")
                    .isEqualTo("981123456")
                    .doesNotContain("+34")
                    .doesNotContain("+")
                    .doesNotContain("34 ");
        }

        @Test
        @DisplayName("fullname carries the last name when only the last name is present (the surname is never dropped)")
        void serialize_fullname_carries_the_last_name_when_only_the_last_name_is_present() throws Exception {
            Address address = aFullAddress();
            Contact contact = Contact.create(
                    PhoneNumber.create("+34", "981123456"),
                    Email.create("user@example.com"),
                    null,
                    ContactPersonLastName.create("Pérez"));
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, contact, identification);
            JsonNode root = MAPPER.readTree(json);

            assertThat(root.get("fullname").asString())
                    .as("a contact with only a last name must carry that last name in obsint.fullname")
                    .isEqualTo("Pérez");
        }

        @Test
        @DisplayName("country uses address.country().name() from the Datom domain — NEVER from the projection")
        void serialize_country_field_uses_address_country_name_not_projection() throws Exception {
            // Domain country: "ES" / "España". The serializer branch uses
            // address.country().name() — it does NOT accept a projection as a parameter
            // (asymmetry documented in ADR-011 §5: the obsint lives in Datom, not in Wingest).
            Address address = Address.create(
                    "CL", "Mayor", "12", null, null,
                    "Madrid", "28013", "Madrid", "ES", "España");
            Contact contact = aFullContact();
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, contact, identification);
            JsonNode root = MAPPER.readTree(json);

            assertThat(root.get("country").asString())
                    .as("country comes from address.country().name() — the Datom domain source, NEVER a projection")
                    .isEqualTo("España");
            assertThat(root.get("iso").asString())
                    .as("iso comes from address.country().code().value() — paired with country")
                    .isEqualTo("ES");
        }
    }

    // --------------------------------------------------------------------
    // Builders — real VOs, no mocks. The only "artificial construction"
    // is that we do NOT use the module CustomerMother (it builds the
    // Customer aggregate, not the primitives this serializer needs).
    // --------------------------------------------------------------------

    private static Address aFullAddress() {
        return Address.create(
                "CL", "Mayor", "12", "1º", "A",
                "Madrid", "28013", "Madrid", "ES", "España");
    }

    private static Contact aFullContact() {
        return Contact.create(
                PhoneNumber.create("+34", "981123456"),
                Email.create("user@example.com"),
                ContactPersonFirstName.create("Juan"),
                ContactPersonLastName.create("Pérez"));
    }

    private static CustomerIdentification aFullIdentification() {
        Country fiscal = Country.create("ES", "España");
        return CustomerIdentification.create(
                Code.create(123),
                fiscal,
                ResidenceType.SPAIN,
                VatNumber.create(fiscal.code(), "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.create(List.of("EMPP")),
                null);
    }
}