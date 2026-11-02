package com.digalco.erp.catalog.infrastructure.erp.wingest.testutil;

import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;

import java.math.BigDecimal;

// The canonical articles of the bridge: the two real Wingest records of the
// `articulo` table used by the sales-note and product integration tests. They
// are entities, not domain products, because the consuming tests persist them
// directly.
public final class ProductEntityMother {

    public static final String CANONICAL_SKU = "000100440";

    public static final String RECONDITIONED_COMPUTER_SKU = "HP00124";

    private ProductEntityMother() {
    }

    public static ProductEntity theCanonicalProduct() {
        ProductEntity product = new ProductEntity();
        product.setCodart(CANONICAL_SKU);
        product.setDes("Comodin");
        product.setComentar("");
        product.setComentar2("");
        product.setDiasgar(new BigDecimal("1"));
        product.setObsoleto(false);
        product.setEanconten("85234910");
        product.setSer(true);
        product.setMatprim(false);
        product.setCodfam("00001");
        product.setTipivaart("N");
        return product;
    }

    public static ProductEntity theReconditionedComputer() {
        ProductEntity product = new ProductEntity();
        product.setCodart(RECONDITIONED_COMPUTER_SKU);
        product.setDes("Ordenador HP 8300 Elite USDT Reacondicionado");
        product.setComentar("Ordenador HP 8300 Elite USDT Reacondicionado");
        product.setComentar2("Equipo reacondicionado - garantia 12 meses");
        product.setDiasgar(new BigDecimal("365"));
        product.setObsoleto(false);
        product.setEanconten("84713000");
        product.setSer(false);
        product.setMatprim(true);
        product.setCodfam("89150");
        product.setTipivaart("N");
        return product;
    }
}
