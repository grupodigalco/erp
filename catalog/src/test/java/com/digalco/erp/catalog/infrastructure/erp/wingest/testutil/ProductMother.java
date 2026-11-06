package com.digalco.erp.catalog.infrastructure.erp.wingest.testutil;

import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

public final class ProductMother {

    private String sku = "PROD-0001";
    private String name = "Taladro percutor 800W";
    private String description = "Taladro percutor professional";
    private int warrantyDays = 24;
    private boolean obsolete = false;
    private String notes = "Entrega en 24h";
    private String category = "HERRAMIENTAS";
    private ProductType type = ProductType.CATALOG;
    private boolean serialTracked = true;
    private String intrastatCode = IntrastatCode.NO_CUSTOMS;
    private ProductVatType vatType = ProductVatType.STANDARD;

    private ProductMother() {
    }

    public static ProductMother aValidProduct() {
        return new ProductMother();
    }

    public ProductMother withSku(String sku) {
        this.sku = sku;
        return this;
    }

    public ProductMother withName(String name) {
        this.name = name;
        return this;
    }

    public ProductMother withDescription(String description) {
        this.description = description;
        return this;
    }

    public ProductMother withoutDescription() {
        this.description = null;
        return this;
    }

    public ProductMother withWarrantyDays(int warrantyDays) {
        this.warrantyDays = warrantyDays;
        return this;
    }

    public ProductMother withObsolete(boolean obsolete) {
        this.obsolete = obsolete;
        return this;
    }

    public ProductMother withNotes(String notes) {
        this.notes = notes;
        return this;
    }

    public ProductMother withoutNotes() {
        this.notes = null;
        return this;
    }

    public ProductMother withCategory(String category) {
        this.category = category;
        return this;
    }

    public ProductMother withType(ProductType type) {
        this.type = type;
        return this;
    }

    public ProductMother withSerialTracked(boolean serialTracked) {
        this.serialTracked = serialTracked;
        return this;
    }

    public ProductMother withIntrastatCode(String intrastatCode) {
        this.intrastatCode = intrastatCode;
        return this;
    }

    public ProductMother withVatType(ProductVatType vatType) {
        this.vatType = vatType;
        return this;
    }

    public Product build() {
        return Product.create(
                ProductSku.create(sku),
                ProductName.create(name),
                description,
                WarrantyDays.create(warrantyDays),
                obsolete,
                notes,
                Category.create(category),
                type,
                serialTracked,
                IntrastatCode.create(intrastatCode),
                vatType);
    }
}
