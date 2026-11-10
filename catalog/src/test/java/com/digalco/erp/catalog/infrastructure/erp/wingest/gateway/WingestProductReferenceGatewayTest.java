package com.digalco.erp.catalog.infrastructure.erp.wingest.gateway;

import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestProductReferenceGateway (articulo existence lookup)")
class WingestProductReferenceGatewayTest {

    private final WingestProductJpaRepository jpaRepository = Mockito.mock(WingestProductJpaRepository.class);
    private final WingestProductReferenceGateway gateway = new WingestProductReferenceGateway(jpaRepository);

    @Test
    @DisplayName("existsBySku returns true when the article row exists")
    void existsBySkuReturnsTrueWhenTheArticleRowExists() {
        when(jpaRepository.existsById("SKU-1")).thenReturn(true);

        assertThat(gateway.existsBySku(ProductSku.create("SKU-1"))).isTrue();
    }

    @Test
    @DisplayName("existsBySku returns false when the article row does not exist")
    void existsBySkuReturnsFalseWhenTheArticleRowDoesNotExist() {
        when(jpaRepository.existsById("SKU-404")).thenReturn(false);

        assertThat(gateway.existsBySku(ProductSku.create("SKU-404"))).isFalse();
    }

    @Test
    @DisplayName("existsBySku trims the sku before the lookup")
    void existsBySkuTrimsTheSkuBeforeTheLookup() {
        when(jpaRepository.existsById("SKU-1")).thenReturn(true);

        assertThat(gateway.existsBySku(ProductSku.create(" SKU-1 "))).isTrue();

        verify(jpaRepository).existsById("SKU-1");
    }

    @Test
    @DisplayName("existsBySku translates a repository failure into a TechnicalFailureException")
    void existsBySkuTranslatesRepositoryFailureIntoTechnicalFailure() {
        when(jpaRepository.existsById("SKU-1"))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        assertThatThrownBy(() -> gateway.existsBySku(ProductSku.create("SKU-1")))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("connection refused");
    }
}
