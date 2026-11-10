package com.digalco.erp.catalog.infrastructure.erp.wingest.mapper;

import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductMother;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProductEntityMapper (articulo projection)")
class ProductEntityMapperTest {

    @Test
    @DisplayName("desIsTruncatedAtTheColumnCap: a longer name is silently truncated to 100 chars")
    void desIsTruncatedAtTheColumnCap() {
        String longName = "N".repeat(150);

        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withName(longName).build(), CategoryCode.create("00001"));

        assertThat(ProductEntityMapper.DES_MAX).isEqualTo(100);
        assertThat(entity.getDes()).hasSize(100);
        assertThat(entity.getDes()).isEqualTo(longName.substring(0, 100));
    }

    @Test
    @DisplayName("desOfExactlyTheCapIsUntouched: a 100-char name is written verbatim")
    void desOfExactlyTheCapIsUntouched() {
        String exactName = "N".repeat(100);

        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withName(exactName).build(), CategoryCode.create("00001"));

        assertThat(entity.getDes()).isEqualTo(exactName);
    }

    @Test
    @DisplayName("serAndMatprimFollowTheProductType: the flags come from the type translator")
    void serAndMatprimFollowTheProductType() {
        ProductEntity service = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withType(ProductType.SERVICE).build(), CategoryCode.create("00001"));
        assertThat(service.isSer()).isTrue();
        assertThat(service.isMatprim()).isFalse();

        ProductEntity physical = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withType(ProductType.CATALOG).build(), CategoryCode.create("00001"));
        assertThat(physical.isSer()).isFalse();
        assertThat(physical.isMatprim()).isTrue();
    }

    @Test
    @DisplayName("diasgarCarriesTheWarrantyDays: the warranty is written as an integer")
    void diasgarCarriesTheWarrantyDays() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withWarrantyDays(24).build(), CategoryCode.create("00001"));

        assertThat(entity.getDiasgar()).isEqualTo(BigDecimal.valueOf(24));
    }

    @Test
    @DisplayName("diasgarCarriesTheNoWarrantySentinel: -1 is written literally")
    void diasgarCarriesTheNoWarrantySentinel() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct()
                        .withWarrantyDays(WarrantyDays.NO_WARRANTY).build(), CategoryCode.create("00001"));

        assertThat(entity.getDiasgar()).isEqualTo(BigDecimal.valueOf(-1));
    }

    @Test
    @DisplayName("obsoletoCarriesTheDomainFlag")
    void obsoletoCarriesTheDomainFlag() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withObsolete(true).build(), CategoryCode.create("00001"));

        assertThat(entity.isObsoleto()).isTrue();
    }

    @Test
    @DisplayName("eancontenCarriesTheIntrastatCode")
    void eancontenCarriesTheIntrastatCode() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withIntrastatCode("12345678").build(), CategoryCode.create("00001"));

        assertThat(entity.getEanconten()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("comentarAndComentar2AreEmptyWhenTheDomainValueIsNull")
    void comentarAndComentar2AreEmptyWhenTheDomainValueIsNull() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withoutDescription().withoutNotes().build(), CategoryCode.create("00001"));

        assertThat(entity.getComentar()).isEmpty();
        assertThat(entity.getComentar2()).isEmpty();
    }

    @Test
    @DisplayName("comentarAndComentar2CarryTheDomainText")
    void comentarAndComentar2CarryTheDomainText() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct()
                        .withDescription("descripcion").withNotes("notas").build(), CategoryCode.create("00001"));

        assertThat(entity.getComentar()).isEqualTo("descripcion");
        assertThat(entity.getComentar2()).isEqualTo("notas");
    }

    @Test
    @DisplayName("codartAndCodfamAreWrittenAsGiven")
    void codartAndCodfamAreWrittenAsGiven() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withSku("SKU-42").build(), CategoryCode.create("00007"));

        assertThat(entity.getCodart()).isEqualTo("SKU-42");
        assertThat(entity.getCodfam()).isEqualTo("00007");
    }

    @Test
    @DisplayName("tipivaartCarriesTheVatTypeCode: the one-char code goes into the column")
    void tipivaartCarriesTheVatTypeCode() {
        ProductEntity entity = ProductEntityMapper.toEntity(
                ProductMother.aValidProduct().withVatType(ProductVatType.REDUCED).build(), CategoryCode.create("00001"));

        assertThat(entity.getTipivaart()).isEqualTo("R");
    }

    @Test
    @DisplayName("toDomainRebuildsTheVatTypeFromThePersistedColumn")
    void toDomainRebuildsTheVatTypeFromThePersistedColumn() {
        Product source = ProductMother.aValidProduct()
                .withVatType(ProductVatType.STANDARD).build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setTipivaart("S");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.vatType()).isEqualTo(ProductVatType.SUPER_REDUCED);
    }

    @Test
    @DisplayName("toDomainKeepsTheIncomingVatTypeWhenTheColumnIsBlank: legacy rows have TIPIVAART = ''")
    void toDomainKeepsTheIncomingVatTypeWhenTheColumnIsBlank() {
        Product source = ProductMother.aValidProduct()
                .withVatType(ProductVatType.SPECIAL).build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setTipivaart("");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.vatType()).isEqualTo(ProductVatType.SPECIAL);
    }

    @Test
    @DisplayName("toDomainRebuildsTheAggregateFromTheReloadedEntity")
    void toDomainRebuildsTheAggregateFromTheReloadedEntity() {
        Product source = ProductMother.aValidProduct().build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setDes("TALADRO TRUNCADO");
        reloaded.setDiasgar(BigDecimal.valueOf(10));
        reloaded.setObsoleto(true);
        reloaded.setEanconten("87654321");
        reloaded.setComentar("descripcion persistida");
        reloaded.setComentar2("notas persistidas");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.sku().value()).isEqualTo(source.sku().value());
        assertThat(rebuilt.name().value()).isEqualTo("TALADRO TRUNCADO");
        assertThat(rebuilt.warrantyDays().value()).isEqualTo(10);
        assertThat(rebuilt.obsolete()).isTrue();
        assertThat(rebuilt.intrastatCode().value()).isEqualTo("87654321");
        assertThat(rebuilt.description()).isEqualTo("descripcion persistida");
        assertThat(rebuilt.notes()).isEqualTo("notas persistidas");
        assertThat(rebuilt.vatType()).isEqualTo(ProductVatType.STANDARD);
    }

    @Test
    @DisplayName("toDomainKeepsTheSourceHeadingWhenTheColumnHoldsAMalformedValue")
    void toDomainKeepsTheSourceHeadingWhenTheColumnHoldsAMalformedValue() {
        Product source = ProductMother.aValidProduct()
                .withIntrastatCode("12345678").build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setEanconten("GARBAGE");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.intrastatCode().value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("toDomainTrimsTheSpacePaddedHeadingOfTheColumn")
    void toDomainTrimsTheSpacePaddedHeadingOfTheColumn() {
        Product source = ProductMother.aValidProduct()
                .withIntrastatCode("12345678").build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setEanconten("12345678   ");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.intrastatCode().value()).isEqualTo("12345678");
    }

    @Test
    @DisplayName("toDomainLoadsALegacyRowWithABlankName: the read path does not re-validate stored data")
    void toDomainLoadsALegacyRowWithABlankName() {
        Product source = ProductMother.aValidProduct().build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setDes("");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.name().value()).isEmpty();
    }

    @Test
    @DisplayName("toDomainLoadsALegacyRowWithAWarrantyOutsideTheCurrentRange: the read path does not re-validate stored data")
    void toDomainLoadsALegacyRowWithAWarrantyOutsideTheCurrentRange() {
        Product source = ProductMother.aValidProduct().build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setDiasgar(BigDecimal.valueOf(-5));

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.warrantyDays().value()).isEqualTo(-5);
    }

    @Test
    @DisplayName("toDomainTrimsTheSpacePaddedSkuOfTheColumn: the padding is removed by the mapper")
    void toDomainTrimsTheSpacePaddedSkuOfTheColumn() {
        Product source = ProductMother.aValidProduct().build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));
        reloaded.setCodart("PROD-0001   ");

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.sku().value()).isEqualTo("PROD-0001");
    }

    @Test
    @DisplayName("toDomainKeepsTheNonPersistedFieldsFromTheSource")
    void toDomainKeepsTheNonPersistedFieldsFromTheSource() {
        Product source = ProductMother.aValidProduct()
                .withCategory("HERRAMIENTAS")
                .withType(ProductType.EXTENSION)
                .withSerialTracked(true)
                .build();
        ProductEntity reloaded = ProductEntityMapper.toEntity(source, CategoryCode.create("00007"));

        Product rebuilt = ProductEntityMapper.toDomain(reloaded, source);

        assertThat(rebuilt.category().value()).isEqualTo("HERRAMIENTAS");
        assertThat(rebuilt.type()).isEqualTo(ProductType.EXTENSION);
        assertThat(rebuilt.serialTracked()).isTrue();
    }
}
