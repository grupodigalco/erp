package com.digalco.erp.purchase.infrastructure.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.shared.domain.exception.InvalidProductSkuException;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ProductReferenceGateway — the vendor neutral adapter of the product reference port")
class ProductReferenceGatewayTest {

    private final LocateProductUseCase locateProductUseCase = mock(LocateProductUseCase.class);

    private final ProductReferenceGateway gateway =
            new ProductReferenceGateway(locateProductUseCase);

    @Test
    @DisplayName("An existing product answers true")
    void existsProduct_answers_true_for_an_existing_product() {
        when(locateProductUseCase.existsBySku(ProductSku.create("ART01"))).thenReturn(true);

        assertThat(gateway.existsProduct(ProductSku.create("ART01"))).isTrue();
    }

    @Test
    @DisplayName("A missing product answers false")
    void existsProduct_answers_false_for_a_missing_product() {
        when(locateProductUseCase.existsBySku(ProductSku.create("ART01"))).thenReturn(false);

        assertThat(gateway.existsProduct(ProductSku.create("ART01"))).isFalse();
    }

    @Test
    @DisplayName("A blank product code is rejected by the value object without asking the ERP")
    void existsProduct_rejects_a_blank_code_without_asking_the_erp() {
        assertThatThrownBy(() -> ProductSku.create("  ")).isInstanceOf(InvalidProductSkuException.class);

        verifyNoInteractions(locateProductUseCase);
    }

    @Test
    @DisplayName("A product code longer than the ERP column is rejected by the value object without asking the ERP")
    void existsProduct_rejects_a_code_longer_than_the_erp_column_without_asking_the_erp() {
        String tooLong = "A".repeat(ProductSku.MAX_LENGTH + 1);

        assertThatThrownBy(() -> ProductSku.create(tooLong)).isInstanceOf(InvalidProductSkuException.class);

        verifyNoInteractions(locateProductUseCase);
    }
}
