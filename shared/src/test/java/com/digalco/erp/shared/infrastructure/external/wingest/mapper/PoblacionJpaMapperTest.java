package com.digalco.erp.shared.infrastructure.external.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntityMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PoblacionJpaMapper}.
 * <p>
 * Five scenarios per design §7.1. Pure record ↔ record tests — no Spring,
 * no JPA, no Mockito. The mapper's defensive trim compensates for the
 * fact that {@code @Id}-annotated fields cannot carry {@code @Convert};
 * the {@code codpos} field is read raw by JPA and the mapper trims it
 * as the second layer (per design §6.4 two-layer trim).
 */
@DisplayName("PoblacionJpaMapper (entity ↔ domain)")
class PoblacionJpaMapperTest {

    @Nested
    @DisplayName("toDomain")
    class ToDomain {

        @Test
        @DisplayName("maps all 5 entity columns to the domain Poblacion record")
        void toDomain_mapsAll5Fields() {
            PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                    .withCodpos("15165")
                    .withPob("A Coruña")
                    .withProv("A Coruña")
                    .withPais("España")
                    .withCodpais("ESP")
                    .build();

            Poblacion p = PoblacionJpaMapper.toDomain(e);

            assertThat(p.codpos().value()).isEqualTo("15165");
            assertThat(p.poblacion()).isEqualTo("A Coruña");
            assertThat(p.provincia()).isEqualTo("A Coruña");
            assertThat(p.pais().value()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("trims CODPOS char(10) padding defensively (entity carries raw @Id field)")
        void toDomain_trimsCodposChar() {
            // JPA reads @Id fields raw (no @Convert allowed on @Id).
            // Simulate a padded value reaching the mapper.
            PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                    .withCodpos("15165     ")
                    .withCodpais("ESP")
                    .build();

            Poblacion p = PoblacionJpaMapper.toDomain(e);

            assertThat(p.codpos().value()).isEqualTo("15165");
        }

        @Test
        @DisplayName("trims CODPAIS char(3) padding defensively (defence in depth)")
        void toDomain_trimsCodpaisChar() {
            // JPA @Convert already trims, but defensive trim in the mapper
            // protects direct unit-test instantiation (no JPA in play).
            PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                    .withCodpos("15165")
                    .withCodpais("ESP ")
                    .build();

            Poblacion p = PoblacionJpaMapper.toDomain(e);

            assertThat(p.pais().value()).isEqualTo("ESP");
        }

        @Test
        @DisplayName("domain VOs auto-normalise: postal code trimmed, country upper-cased")
        void toDomain_componentsAutoNormalised() {
            PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                    .withCodpos("  15165  ")
                    .withCodpais("esp")
                    .build();

            Poblacion p = PoblacionJpaMapper.toDomain(e);

            assertThat(p.codpos().value()).isEqualTo("15165");
            assertThat(p.pais().value()).isEqualTo("ESP");
        }
    }

    @Nested
    @DisplayName("toJpa")
    class ToJpa {

        @Test
        @DisplayName("maps the 4 domain-derived columns back; pais-name left empty (not in domain)")
        void toJpa_mapsAll5Fields() {
            Poblacion p = new Poblacion(
                    new PostalCode("15165"),
                    "A Coruña",
                    "A Coruña",
                    new Pais("ESP"));

            PoblacionEntity e = PoblacionJpaMapper.toJpa(p);

            assertThat(e.getCodpos()).isEqualTo("15165");
            assertThat(e.getPob()).isEqualTo("A Coruña");
            assertThat(e.getProv()).isEqualTo("A Coruña");
            assertThat(e.getCodpais()).isEqualTo("ESP");
            // pais-name is not carried in the domain; mapper leaves the entity's safe-default empty string.
            assertThat(e.getPais()).isEmpty();
        }

        @Test
        @DisplayName("toDomain ↔ toJpa round-trip is identity")
        void toJpa_roundTrip() {
            Poblacion original = new Poblacion(
                    new PostalCode("28001"),
                    "Madrid",
                    "Madrid",
                    new Pais("ESP"));

            PoblacionEntity jpa = PoblacionJpaMapper.toJpa(original);
            Poblacion back = PoblacionJpaMapper.toDomain(jpa);

            assertThat(back).isEqualTo(original);
        }
    }
}
