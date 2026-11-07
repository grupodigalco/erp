package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("WingestProductReferenceGateway — the Wingest adapter of the product reference port")
class WingestProductReferenceGatewayTest {

    private final LocateProductUseCase locateProductUseCase = mock(LocateProductUseCase.class);

    private final WingestProductReferenceGateway gateway =
            new WingestProductReferenceGateway(locateProductUseCase);

    @Test
    @DisplayName("An existing product answers true")
    void existsProduct_answers_true_for_an_existing_product() {
        when(locateProductUseCase.existsBySku(ProductSku.create("ART01"))).thenReturn(true);

        assertThat(gateway.existsProduct("ART01")).isTrue();
    }

    @Test
    @DisplayName("A missing product answers false")
    void existsProduct_answers_false_for_a_missing_product() {
        when(locateProductUseCase.existsBySku(ProductSku.create("ART01"))).thenReturn(false);

        assertThat(gateway.existsProduct("ART01")).isFalse();
    }

    @Test
    @DisplayName("A blank product code answers false without asking the ERP")
    void existsProduct_answers_false_for_a_blank_code_without_asking_the_erp() {
        assertThatNoException().isThrownBy(() -> gateway.existsProduct("  "));

        assertThat(gateway.existsProduct("  ")).isFalse();
        verifyNoInteractions(locateProductUseCase);
    }

    @Test
    @DisplayName("A product code longer than the ERP column answers false without asking the ERP")
    void existsProduct_answers_false_for_a_code_longer_than_the_erp_column_without_asking_the_erp() {
        String tooLong = "A".repeat(ProductSku.MAX_LENGTH + 1);

        assertThatNoException().isThrownBy(() -> gateway.existsProduct(tooLong));

        assertThat(gateway.existsProduct(tooLong)).isFalse();
        verifyNoInteractions(locateProductUseCase);
    }

    @Test
    @DisplayName("A null product code answers false without asking the ERP")
    void existsProduct_answers_false_for_a_null_code_without_asking_the_erp() {
        assertThatNoException().isThrownBy(() -> gateway.existsProduct(null));

        assertThat(gateway.existsProduct(null)).isFalse();
        verifyNoInteractions(locateProductUseCase);
    }
}
