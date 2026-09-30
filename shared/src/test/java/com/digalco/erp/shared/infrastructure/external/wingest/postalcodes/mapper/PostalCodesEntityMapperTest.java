package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntityMother;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PostalCodesEntityMapper}.
 * <p>
 * Four scenarios per design &sect;7.1. Pure record &harr; record tests &mdash; no Spring,
 * no JPA, no Mockito. The mapper's defensive trim compensates for the
 * fact that {@code @Id}-annotated fields cannot carry {@code @Convert};
 * the {@code codpos} field is read raw by JPA and the mapper trims it
 * as the second layer (per design &sect;6.4 two-layer trim).
 *
 * <p>Post T-C9: the mapper projects entity &rarr;
 * {@link PostalCodeProjection}; there is no {@code toJpa} (postal codes are
 * reference data, never written back).
 */
@DisplayName("PostalCodesEntityMapper (entity -> projection)")
class PostalCodesEntityMapperTest {

    @Nested
    @DisplayName("toProjection")
    class ToProjection {

        @Test
        @DisplayName("maps all 5 entity columns to the projection record")
        void toProjection_mapsAll5Fields() {
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                    .withCodpos("15165")
                    .withPob("A Coruña")
                    .withProv("A Coruña")
                    .withCountry("España")
                    .withCodpais("ES")
                    .build();

            PostalCodeProjection p = PostalCodesEntityMapper.toProjection(e);

            assertThat(p.codpos()).isEqualTo("15165");
            assertThat(p.city()).isEqualTo("A Coruña");
            assertThat(p.province()).isEqualTo("A Coruña");
            assertThat(p.country()).isEqualTo("España");
            assertThat(p.countryCode()).isEqualTo("ES");
        }

        @Test
        @DisplayName("trims CODPOS char(10) padding defensively (entity carries raw @Id field)")
        void toProjection_trimsCodposChar() {
            // JPA reads @Id fields raw (no @Convert allowed on @Id).
            // Simulate a padded value reaching the mapper.
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                    .withCodpos("15165     ")
                    .withCodpais("ES")
                    .build();

            PostalCodeProjection p = PostalCodesEntityMapper.toProjection(e);

            assertThat(p.codpos()).isEqualTo("15165");
        }

        @Test
        @DisplayName("trims CODPAIS char(3) padding defensively (defence in depth)")
        void toProjection_trimsCodpaisChar() {
            // JPA @Convert already trims, but defensive trim in the mapper
            // protects direct unit-test instantiation (no JPA in play).
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                    .withCodpos("15165")
                    .withCodpais("ES ")
                    .build();

            PostalCodeProjection p = PostalCodesEntityMapper.toProjection(e);

            assertThat(p.countryCode()).isEqualTo("ES");
        }

        @Test
        @DisplayName("defensive trim on PAIS varchar preserves no-op semantics")
        void toProjection_trimsPaisVarchar() {
            // PAIS is varchar and not trimmed by JPA. The mapper's defensive
            // trim on the country name is a no-op for varchar but does not
            // alter the value when there is no surrounding whitespace.
            PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                    .withCodpos("15165")
                    .withPob("A Coruña")
                    .withProv("A Coruña")
                    .withCountry("España")
                    .withCodpais("ES")
                    .build();

            PostalCodeProjection p = PostalCodesEntityMapper.toProjection(e);

            assertThat(p.country()).isEqualTo("España");
        }
    }
}
