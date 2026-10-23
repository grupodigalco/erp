package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.geography.InvalidCountryException;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CountryColumnResolver (alpha-2 derivation + Country projection)")
class CountryColumnResolverTest {

    @Nested
    @DisplayName("resolveCountryCode: reads the entity identification and delegates to the Wingest rule")
    class ResolveCountryCode {

        @Test
        @DisplayName("tipivacl2 = 1 (SPAIN) → 'ES'")
        void spain_tipivacl2_maps_to_ES() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000001)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();

            assertThat(CountryColumnResolver.resolveCountryCode(entity).value()).isEqualTo("ES");
        }

        @Test
        @DisplayName("tipivacl2 = 2 (EU) + cif 'PT123456789' → 'PT'")
        void eu_tipivacl2_ptCif_maps_to_PT() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000002)
                    .withCif("PT123456789")
                    .withTipivacl2(2)
                    .build();

            assertThat(CountryColumnResolver.resolveCountryCode(entity).value()).isEqualTo("PT");
        }

        @Test
        @DisplayName("cif null + tipivacl2 = 2 → 'ES' (no NPE)")
        void null_cif_euTipivacl2_maps_to_ES() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9000006)
                    .withCif(null)
                    .withTipivacl2(2)
                    .build();

            assertThat(CountryColumnResolver.resolveCountryCode(entity).value())
                    .as("A null cif with non-Spain tipivacl2 must NOT throw — falls back to ES")
                    .isEqualTo("ES");
        }
    }

    @Nested
    @DisplayName("resolveCountry: entity + PostalCodeProjection → Country")
    class ResolveCountry {

        @Test
        @DisplayName("PostalCodeProjection ES → Country(code='ES', name='España')")
        void projection_ES_builds_Spain_country() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100101)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", "A Coruña", "A Coruña", "España", "ES");

            var country = CountryColumnResolver.resolveCountry(entity, projection);

            assertThat(country.code().value()).isEqualTo("ES");
            assertThat(country.name()).isEqualTo("España");
        }

        @Test
        @DisplayName("PostalCodeProjection PT → Country(code='PT', name='Portugal')")
        void projection_PT_builds_Portugal_country() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100102)
                    .withCif("PT123456789")
                    .withTipivacl2(2)
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "1000-001", "Lisboa", "Lisboa", "Portugal", "PT");

            var country = CountryColumnResolver.resolveCountry(entity, projection);

            assertThat(country.code().value()).isEqualTo("PT");
            assertThat(country.name()).isEqualTo("Portugal");
        }

        @Test
        @DisplayName("PostalCodeProjection with an invalid alpha-2 ('ESP') → InvalidCountryException")
        void projection_with_invalid_alpha2_throws_InvalidCountryException() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100106)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", "A Coruña", "A Coruña", "España", "ESP");

            assertThatThrownBy(() -> CountryColumnResolver.resolveCountry(entity, projection))
                    .isInstanceOf(InvalidCountryException.class);
        }

        @Test
        @DisplayName("projection null + empty address → ES placeholder (code='ES', name=null)")
        void projection_null_empty_address_builds_ES_placeholder_null_name() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100103)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            entity.getAddress().setCal1("");
            entity.getAddress().setCal2("");
            entity.getAddress().setCodpos("");
            entity.getAddress().setPob("");
            entity.getAddress().setEstado("");
            entity.getAddress().setPais("");
            entity.getAddress().setUsuprop("");

            var country = CountryColumnResolver.resolveCountry(entity, null);

            assertThat(country.code().value())
                    .as("Without a projection and without a persisted address, code is the ES placeholder")
                    .isEqualTo("ES");
            assertThat(country.name())
                    .as("Without a projection and without a persisted address, name is null")
                    .isNull();
        }

        @Test
        @DisplayName("projection null + populated address → ES code, address.pais as name (fallback)")
        void projection_null_populated_address_falls_back_to_entity_pais() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100104)
                    .withCif("B12345678")
                    .withTipivacl2(1)
                    .build();
            // The Mother default ships pais='ESPAÑA'.
            assertThat(entity.getAddress().getPais()).isEqualTo("ESPAÑA");

            var country = CountryColumnResolver.resolveCountry(entity, null);

            assertThat(country.code().value())
                    .as("Without a projection, code stays the ES placeholder — the entity doesn't store the alpha-2")
                    .isEqualTo("ES");
            assertThat(country.name())
                    .as("Without a projection we fall back to the persisted address.pais")
                    .isEqualTo("ESPAÑA");
        }

        @Test
        @DisplayName("projection present always wins over entity.address.pais (Wingest is the source)")
        void projection_present_always_wins_over_entity_pais() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(9100105)
                    .withCif("FR12345678901")
                    .withTipivacl2(2)
                    .build();
            entity.getAddress().setPais("ESPAÑA");
            PostalCodeProjection projection = new PostalCodeProjection(
                    "75001", "Paris", "Île-de-France", "France", "FR");

            var country = CountryColumnResolver.resolveCountry(entity, projection);

            assertThat(country.code().value())
                    .as("The projection is the source for the alpha-2 code when present")
                    .isEqualTo("FR");
            assertThat(country.name())
                    .as("The projection's country name wins over the stale entity.address.pais")
                    .isEqualTo("France");
        }
    }
}