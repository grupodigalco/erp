package com.digalco.erp.catalog.infrastructure.erp.wingest.mapper;

import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.ProductVatTypeColumnTranslator;

import java.math.BigDecimal;

public final class ProductEntityMapper {

    // Cap mirrors @Column(length = 100) on ProductEntity.des
    public static final int DES_MAX = 100;

    private ProductEntityMapper() {
    }

    public static ProductEntity toEntity(Product product, CategoryCode categoryCode) {
        ProductEntity entity = new ProductEntity();
        // CODART is a char(N) column and the @Id cannot carry the trimming
        // converter (Hibernate forbids it), so the padding is removed here.
        entity.setCodart(product.sku().value().trim());
        // DES is a derived (display) field: it is truncated silently, it never
        // travels on a fiscal document.
        entity.setDes(MappingUtils.truncate(product.name().value(), DES_MAX));
        entity.setComentar(product.description() == null ? "" : product.description());
        entity.setComentar2(product.notes() == null ? "" : product.notes());
        entity.setDiasgar(BigDecimal.valueOf(product.warrantyDays().value()));
        entity.setObsoleto(product.obsolete());
        entity.setEanconten(product.intrastatCode().value());

        ProductTypeFlagsTranslator.Flags flags = ProductTypeFlagsTranslator.of(product.type());
        entity.setSer(flags.service());
        entity.setMatprim(flags.rawMaterial());

        entity.setCodfam(categoryCode.value());
        // TIPIVAART is a char(1): the physical code goes in, not the enum name.
        entity.setTipivaart(ProductVatTypeColumnTranslator.toColumn(product.vatType()));
        return entity;
    }

    public static Product toDomain(ProductEntity entity, Product source) {
        // articulo stores no column for category, type or serialTracked (the
        // category is persisted derived as CODFAM and SER/MATPRIM do not
        // discriminate the four physical types), so those three come from the
        // source aggregate while every persisted field comes from the reloaded
        // row.
        //
        // The aggregate and its value objects are built through the bypass
        // constructors (ADR-007 §3.1): the row is already stored, and a legacy
        // row written before an invariant existed must still load. The read
        // path never re-validates persisted data.
        //
        // CODART is a char(N) column and the @Id cannot carry the trimming
        // converter (Hibernate forbids it), so the padding is removed here
        // (ADR-007 §3.2). DES is trimmed by the TrimmedStringConverter of the
        // entity.
        return new Product(
                new ProductSku(entity.getCodart().trim()),
                new ProductName(entity.getDes()),
                entity.getComentar(),
                new WarrantyDays(entity.getDiasgar().intValue()),
                entity.isObsoleto(),
                entity.getComentar2(),
                source.category(),
                source.type(),
                source.serialTracked(),
                intrastatCodeOf(entity, source),
                vatTypeOf(entity, source));
    }

    // EANCONTEN is a char(13) slot that may hold a legacy or malformed heading: the bridge is
    // stateless (ADR-001), so a row written before the current rule cannot be changed and the
    // read path degrades to the heading Datom sent instead of failing the whole read.
    private static IntrastatCode intrastatCodeOf(ProductEntity entity, Product source) {
        return IntrastatCode.find(entity.getEanconten())
                .orElse(source.intrastatCode());
    }

    private static ProductVatType vatTypeOf(ProductEntity entity, Product source) {
        // TIPIVAART has DEFAULT '' in Wingest, so rows written before the VAT
        // type existed carry a blank value that is not a valid code: the type
        // Datom sent is kept instead of failing the read path.
        return ProductVatTypeColumnTranslator.toDomain(entity.getTipivaart())
                .orElse(source.vatType());
    }
}
