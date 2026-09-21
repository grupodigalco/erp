package com.digalco.erp.shared.infrastructure.external.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntityMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PostalCodesEntityMapper}.
 * <p>
 * Five scenarios per design &sect;7.1. Pure record &harr; record tests &mdash; no Spring,
 * no JPA, no Mockito. The mapper's defensive trim compensates for the
 * fact that {@code @Id}-annotated fields cannot carry {@code @Convert};
 * the {@code codpos} field is read raw by JPA and the mapper trims it
 * as the second layer (per design &sect;6.4 two-layer trim).
 */
@DisplayName("PostalCodesEntityMapper (entity ↔ domain)")
class PostalCodesEntityMapperTest {

    @Nested
    @DisplayName("toDomain")
    class ToDomain {

        @Test
        @DisplayName("maps all 5 entity columns to the domain PostalCodeEntry record")
        void toDomain_mapsAll5Fields() {
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeEntry()
                    .withCodpos("15165")
                    .withPob("A Coruña")
                    .withProv("A Coruña")
                    .withCountry("España")
                    .withCodpais("ESP")
                    .build();

            PostalCodeEntry p = PostalCodesEntityMapper.toDomain(e);

            assertThat(p.postalCode().value()).isEqualTo("15165");
            assertThat(p.city()).isEqualTo("A Coruña");
            assertThat(p.province()).isEqualTo("A Coruña");
            assertThat(p.country().code()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("trims CODPOS char(10) padding defensively (entity carries raw @Id field)")
        void toDomain_trimsCodposChar() {
            // JPA reads @Id fields raw (no @Convert allowed on @Id).
            // Simulate a padded value reaching the mapper.
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeEntry()
                    .withCodpos("15165     ")
                    .withCodpais("ESP")
                    .build();

            PostalCodeEntry p = PostalCodesEntityMapper.toDomain(e);

            assertThat(p.postalCode().value()).isEqualTo("15165");
        }

        @Test
        @DisplayName("trims CODPAIS char(3) padding defensively (defence in depth)")
        void toDomain_trimsCodpaisChar() {
            // JPA @Convert already trims, but defensive trim in the mapper
            // protects direct unit-test instantiation (no JPA in play).
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeEntry()
                    .withCodpos("15165")
                    .withCodpais("ESP ")
                    .build();

            PostalCodeEntry p = PostalCodesEntityMapper.toDomain(e);

            assertThat(p.country().code()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("domain VOs auto-normalise: postal code trimmed, country upper-cased")
        void toDomain_componentsAutoNormalised() {
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeEntry()
                    .withCodpos("  15165  ")
                    .withCodpais("esp")
                    .build();

            PostalCodeEntry p = PostalCodesEntityMapper.toDomain(e);

            assertThat(p.postalCode().value()).isEqualTo("15165");
            assertThat(p.country().code()).isEqualTo("ESP");
        }
    }

    @Nested
    @DisplayName("toJpa")
    class ToJpa {

        @Test
        @DisplayName("maps the 4 domain-derived columns back; pais-name left empty (not in domain)")
        void toJpa_mapsAll5Fields() {
            PostalCodeEntry p = new PostalCodeEntry(
                    new PostalCode("15165"),
                    "A Coruña",
                    "A Coruña",
                    new Country("ESP"));

            PostalCodesEntity e = PostalCodesEntityMapper.toJpa(p);

            assertThat(e.getCodpos()).isEqualTo("15165");
            assertThat(e.getPob()).isEqualTo("A Coruña");
            assertThat(e.getProv()).isEqualTo("A Coruña");
            assertThat(e.getCodpais()).isEqualTo("ESP");
            // pais-name is not carried in the domain; mapper leaves the entity's safe-default empty string.
            assertThat(e.getCountry()).isEmpty();
        }

        @Test
        @DisplayName("toDomain ↔ toJpa round-trip is identity")
        void toJpa_roundTrip() {
            PostalCodeEntry original = new PostalCodeEntry(
                    new PostalCode("28001"),
                    "Madrid",
                    "Madrid",
                    new Country("ESP"));

            PostalCodesEntity jpa = PostalCodesEntityMapper.toJpa(original);
            PostalCodeEntry back = PostalCodesEntityMapper.toDomain(jpa);

            assertThat(back).isEqualTo(original);
        }
    }
}
