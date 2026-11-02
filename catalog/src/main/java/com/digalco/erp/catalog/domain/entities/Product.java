package com.digalco.erp.catalog.domain.entities;

import com.digalco.erp.catalog.domain.exception.InvalidProductException;
import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

public final class Product {

    private final ProductSku sku;
    private final ProductName name;
    private final String description;
    private final WarrantyDays warrantyDays;
    private final boolean obsolete;
    private final String notes;
    private final Category category;
    private final ProductType type;
    private final boolean serialTracked;
    private final IntrastatCode intrastatCode;
    private final ProductVatType vatType;

    public Product(ProductSku sku,
                   ProductName name,
                   String description,
                   WarrantyDays warrantyDays,
                   boolean obsolete,
                   String notes,
                   Category category,
                   ProductType type,
                   boolean serialTracked,
                   IntrastatCode intrastatCode,
                   ProductVatType vatType) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.warrantyDays = warrantyDays;
        this.obsolete = obsolete;
        this.notes = notes;
        this.category = category;
        this.type = type;
        this.serialTracked = serialTracked;
        this.intrastatCode = intrastatCode;
        this.vatType = vatType;
    }

    public static Product create(ProductSku sku,
                                 ProductName name,
                                 String description,
                                 WarrantyDays warrantyDays,
                                 boolean obsolete,
                                 String notes,
                                 Category category,
                                 ProductType type,
                                 boolean serialTracked,
                                 IntrastatCode intrastatCode,
                                 ProductVatType vatType) {
        requireNonNull(sku, "sku");
        requireNonNull(name, "name");
        requireNonNull(warrantyDays, "warrantyDays");
        requireNonNull(category, "category");
        requireNonNull(type, "type");
        requireNonNull(intrastatCode, "intrastatCode");
        requireNonNull(vatType, "vatType");
        return new Product(sku, name, description, warrantyDays, obsolete, notes,
                category, type, serialTracked, intrastatCode, vatType);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidProductException(fieldName);
        }
        return value;
    }

    public ProductSku sku() {
        return sku;
    }

    public ProductName name() {
        return name;
    }

    public String description() {
        return description;
    }

    public WarrantyDays warrantyDays() {
        return warrantyDays;
    }

    public boolean obsolete() {
        return obsolete;
    }

    public String notes() {
        return notes;
    }

    public Category category() {
        return category;
    }

    public ProductType type() {
        return type;
    }

    public boolean serialTracked() {
        return serialTracked;
    }

    public IntrastatCode intrastatCode() {
        return intrastatCode;
    }

    public ProductVatType vatType() {
        return vatType;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Product other
                && this.sku.value().equals(other.sku.value());
    }

    @Override
    public int hashCode() {
        return sku.value().hashCode();
    }

    @Override
    public String toString() {
        return "Product{sku=" + (sku == null ? null : sku.value())
                + ", name=" + (name == null ? null : name.value())
                + ", type=" + type
                + ", category=" + (category == null ? null : category.value())
                + ", obsolete=" + obsolete + "}";
    }
}
