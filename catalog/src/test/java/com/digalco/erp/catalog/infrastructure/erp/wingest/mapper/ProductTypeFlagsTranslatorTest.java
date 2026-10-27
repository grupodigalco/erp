package com.digalco.erp.catalog.infrastructure.erp.wingest.mapper;

import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProductTypeFlagsTranslator (SER / MATPRIM by ProductType)")
class ProductTypeFlagsTranslatorTest {

    @Test
    @DisplayName("serviceTypesAreFlaggedAsSerialAndNotPrimaryMaterial")
    void serviceTypesAreFlaggedAsSerialAndNotPrimaryMaterial() {
        for (ProductType type : new ProductType[]{
                ProductType.KIT,
                ProductType.PACK,
                ProductType.RESIDUE,
                ProductType.SERVICE,
                ProductType.EXTENSION,
                ProductType.WARRANTY}) {
            ProductTypeFlagsTranslator.Flags flags = ProductTypeFlagsTranslator.of(type);

            assertThat(flags.service()).as("%s must be SER", type).isTrue();
            assertThat(flags.rawMaterial()).as("%s must not be MATPRIM", type).isFalse();
        }
    }

    @Test
    @DisplayName("physicalTypesAreFlaggedAsPrimaryMaterialAndNotSerial")
    void physicalTypesAreFlaggedAsPrimaryMaterialAndNotSerial() {
        for (ProductType type : new ProductType[]{
                ProductType.CATALOG,
                ProductType.SHOWCASE,
                ProductType.PAVA,
                ProductType.PROST}) {
            ProductTypeFlagsTranslator.Flags flags = ProductTypeFlagsTranslator.of(type);

            assertThat(flags.service()).as("%s must not be SER", type).isFalse();
            assertThat(flags.rawMaterial()).as("%s must be MATPRIM", type).isTrue();
        }
    }

    @Test
    @DisplayName("everyProductTypeIsClassified: the switch covers the whole enum")
    void everyProductTypeIsClassified() {
        for (ProductType type : ProductType.values()) {
            ProductTypeFlagsTranslator.Flags flags = ProductTypeFlagsTranslator.of(type);

            assertThat(flags.service() ^ flags.rawMaterial())
                    .as("%s must be classified either as service or as physical product", type)
                    .isTrue();
        }
    }
}
