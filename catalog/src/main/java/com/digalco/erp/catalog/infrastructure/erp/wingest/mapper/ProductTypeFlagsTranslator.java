package com.digalco.erp.catalog.infrastructure.erp.wingest.mapper;

import com.digalco.erp.catalog.domain.valueobjects.ProductType;

public final class ProductTypeFlagsTranslator {

    private ProductTypeFlagsTranslator() {
    }

    public record Flags(boolean service, boolean rawMaterial) {
    }

    // The switch is exhaustive on purpose: a new ProductType breaks the
    // compilation until someone decides whether it is a service (SER) or a
    // physical product (MATPRIM) in the Wingest columns.
    public static Flags of(ProductType type) {
        return switch (type) {
            case KIT, PACK, RESIDUE, SERVICE, EXTENSION, WARRANTY -> new Flags(true, false);
            case CATALOG, SHOWCASE, PAVA, PROST -> new Flags(false, true);
        };
    }
}
