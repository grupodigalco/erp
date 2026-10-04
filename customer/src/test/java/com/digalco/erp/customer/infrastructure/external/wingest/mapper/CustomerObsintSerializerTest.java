package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName;
import com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.Email;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.PhoneNumber;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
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

@DisplayName("CustomerObsintSerializer (obsint JSON payload: 11 claves en orden legacy)")
class CustomerObsintSerializerTest {

    // ====================================================================
    // serialize(address, contact, identification)
    //
    // El payload es el blob JSON que va a la columna Wingest `obsint`
    // (varchar(MAX)). El orden de claves es legacy y NO se puede cambiar
    // sin romper el contrato de integradores aguas abajo:
    //
    //   fullname, company, nif, address, city, postcode, state,
    //   country, iso, email, phone
    //
    // Para cada clave:
    //   - contact null  → fullname/email/phone colapsan a "" (los demás se mantienen)
    //   - country       → SIEMPRE address.country().name() del dominio Datom (no projection)
    //   - phone         → SIEMPRE PhoneNumber.localNumber() (prefijo descartado)
    //   - address       → AddressFormatter.formatStreet(...) sobre los sub-VOs
    //   - city/postcode → address.city().value() / postalCode().value() verbatim
    //   - state         → address.province().value()  (province del dominio, no del projection)
    //   - iso           → address.country().code().value()
    //   - company/nif   → identification.legalName().value() / vatNumber().value()
    //   - fullname      → ContactNameFormatter.format(first, last) — last null/blank → first
    // ====================================================================

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final CustomerObsintSerializer serializer = new CustomerObsintSerializer();

    @Nested
    @DisplayName("legacy key order (fullname, company, nif, address, city, postcode, state, country, iso, email, phone)")
    class KeyOrder {

        @Test
        @DisplayName("Payload completo → 11 claves en orden legacy con valores del dominio")
        void serialize_full_payload_produces_json_with_legacy_key_order() throws Exception {
            CustomerAddress address = aFullAddress();
            CustomerContact contact = aFullContact();
            CustomerIdentification identification = aFullIdentification();

            String json = serializer.serialize(address, contact, identification);

            // Parseamos con el mismo JsonMapper que usa el serializer: ObjectNode
            // preserva el orden de inserción, así que iterar .properties() da las
            // claves en el orden legacy del contrato.
            JsonNode root = MAPPER.readTree(json);
            List<String> keys = new ArrayList<>();
            for (Map.Entry<String, JsonNode> entry : root.properties()) {
                keys.add(entry.getKey());
            }

            assertThat(keys)
                    .as("obsint JSON key order is legacy and contractually frozen — integradores downstream parsean por posición")
                    .containsExactly(
                            "fullname", "company", "nif", "address", "city", "postcode",
                            "state", "country", "iso", "email", "phone");
        }
    }

    @Nested
    @DisplayName("null contact — ramas defensivas del serializer")
    class NullContact {

        @Test
        @DisplayName("contact == null → fullname / email / phone colapsan a '' (sin NPE); resto del payload se mantiene")
        void serialize_null_contact_renders_personal_fields_as_empty_strings() throws Exception {
            CustomerAddress address = aFullAddress();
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

            // Sanity: el resto del payload sigue reflejando el dominio.
            assertThat(root.get("company").asString()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(root.get("city").asString()).isEqualTo("Madrid");
            assertThat(root.get("country").asString()).isEqualTo("España");
            assertThat(root.get("iso").asString()).isEqualTo("ES");
        }
    }

    @Nested
    @DisplayName("phone / country sources (ADR-011 §5 + decisión transportistas)")
    class DomainSources {

        @Test
        @DisplayName("phone usa PhoneNumber.localNumber() — prefijo internacional '+34' descartado")
        void serialize_phone_field_uses_localNumber_without_international_prefix() throws Exception {
            CustomerAddress address = aFullAddress();
            // Contact con prefijo internacional explícito — el serializer debe
            // emitir SOLO el subscriberNumber (981123456), NO "+34981123456" ni
            // "+34 981123456".
            CustomerContact contact = CustomerContact.create(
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
        @DisplayName("country usa address.country().name() del dominio Datom — NUNCA del projection")
        void serialize_country_field_uses_address_country_name_not_projection() throws Exception {
            // Country del dominio: "ES" / "España". La rama del serializer usa
            // address.country().name() — NO acepta projection como parámetro
            // (asimetría documentada en ADR-011 §5: el obsint vive en Datom, no en Wingest).
            CustomerAddress address = CustomerAddress.create(
                    "CL", "Mayor", "12", null, null,
                    "Madrid", "28013", "Madrid", "ES", "España");
            CustomerContact contact = aFullContact();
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
    // Builders — VOs reales, no mocks. La única "construcción artificial"
    // es que NO usamos el CustomerMother del módulo (éste construye el
    // aggregate Customer, no las primitivas que necesita este serializer).
    // --------------------------------------------------------------------

    private static CustomerAddress aFullAddress() {
        return CustomerAddress.create(
                "CL", "Mayor", "12", "1º", "A",
                "Madrid", "28013", "Madrid", "ES", "España");
    }

    private static CustomerContact aFullContact() {
        return CustomerContact.create(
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
                Activity.of(List.of("EMPP")),
                null);
    }
}