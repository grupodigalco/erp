package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.catalog.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@DisplayName("LocateProductUseCaseImpl (product reference lookup)")
class LocateProductUseCaseImplTest {

    private final ErpProductReferenceGateway gateway = Mockito.mock(ErpProductReferenceGateway.class);
    private final LocateProductUseCase useCase = new LocateProductUseCaseImpl(gateway);

    @Test
    @DisplayName("existsBySku returns true when the product exists in the ERP")
    void existsBySkuReturnsTrueWhenProductExists() {
        when(gateway.existsBySku(ProductSku.create("SKU-1"))).thenReturn(true);

        assertThat(useCase.existsBySku(ProductSku.create("SKU-1"))).isTrue();
    }

    @Test
    @DisplayName("existsBySku returns false when the product does not exist in the ERP")
    void existsBySkuReturnsFalseWhenProductDoesNotExist() {
        when(gateway.existsBySku(ProductSku.create("SKU-404"))).thenReturn(false);

        assertThat(useCase.existsBySku(ProductSku.create("SKU-404"))).isFalse();
    }
}
