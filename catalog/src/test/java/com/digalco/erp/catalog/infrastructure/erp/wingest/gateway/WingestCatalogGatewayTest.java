package com.digalco.erp.catalog.infrastructure.erp.wingest.gateway;

import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import com.digalco.erp.catalog.infrastructure.erp.wingest.mapper.ProductEntityMapper;
import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductMother;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WingestCatalogGateway (port impl)")
class WingestCatalogGatewayTest {

    @Mock
    private CategoryCodeResolver categoryCodeResolver;

    @Mock
    private WingestProductJpaRepository jpaRepository;

    @InjectMocks
    private WingestCatalogGateway gateway;

    @Test
    @DisplayName("happyPathReturnsTheReloadedProduct: the saved row is re-read and projected")
    void happyPathReturnsTheReloadedProduct() {
        Product input = ProductMother.aValidProduct().withSku("SKU-42").build();
        when(categoryCodeResolver.resolve(eq("HERRAMIENTAS"))).thenReturn(CategoryCode.create("00007"));
        ProductEntity saved = ProductEntityMapper.toEntity(input, CategoryCode.create("00007"));
        when(jpaRepository.save(any(ProductEntity.class))).thenReturn(saved);
        when(jpaRepository.findById(eq("SKU-42"))).thenReturn(Optional.of(saved));

        Result<Product, TechnicalError> result = gateway.syncProduct(input);

        assertThat(result).isInstanceOf(Result.Ok.class);
        Product persisted = ((Result.Ok<Product, TechnicalError>) result).value();
        assertThat(persisted.sku().value()).isEqualTo("SKU-42");
        assertThat(persisted.category().value()).isEqualTo(input.category().value());
    }

    @Test
    @DisplayName("persistenceFailureBecomesATechnicalError: DataAccessException -> Result.Error")
    void persistenceFailureBecomesATechnicalError() {
        Product input = ProductMother.aValidProduct().build();
        when(categoryCodeResolver.resolve(eq("HERRAMIENTAS"))).thenReturn(CategoryCode.create("00007"));
        when(jpaRepository.save(any(ProductEntity.class)))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        Result<Product, TechnicalError> result = gateway.syncProduct(input);

        assertThat(result).isInstanceOf(Result.Error.class);
        TechnicalError cause = ((Result.Error<Product, TechnicalError>) result).cause();
        assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
        assertThat(cause.message()).contains("connectivity").contains("connection refused");
    }

    @Test
    @DisplayName("theReloadThatFindsNoRowBecomesATechnicalError: a missing row after the UPSERT is a technical error")
    void theReloadThatFindsNoRowBecomesATechnicalError() {
        Product input = ProductMother.aValidProduct().withSku("SKU-42").build();
        when(categoryCodeResolver.resolve(eq("HERRAMIENTAS"))).thenReturn(CategoryCode.create("00007"));
        when(jpaRepository.save(any(ProductEntity.class)))
                .thenReturn(ProductEntityMapper.toEntity(input, CategoryCode.create("00007")));
        when(jpaRepository.findById(eq("SKU-42"))).thenReturn(Optional.empty());

        Result<Product, TechnicalError> result = gateway.syncProduct(input);

        assertThat(result).isInstanceOf(Result.Error.class);
        TechnicalError cause = ((Result.Error<Product, TechnicalError>) result).cause();
        assertThat(cause).isInstanceOf(TechnicalError.PersistenceFailure.class);
        assertThat(cause.message()).contains("persistence_failure").contains("missing after save");
    }

    @Test
    @DisplayName("theCategoryResolverIsConsultedWithTheCategoryText: the CODFAM comes from the resolver")
    void theCategoryResolverIsConsultedWithTheCategoryText() {
        Product input = ProductMother.aValidProduct().withCategory("PINTURAS").build();
        when(categoryCodeResolver.resolve(eq("PINTURAS"))).thenReturn(CategoryCode.create("00012"));
        ProductEntity saved = ProductEntityMapper.toEntity(input, CategoryCode.create("00012"));
        when(jpaRepository.save(any(ProductEntity.class))).thenReturn(saved);
        when(jpaRepository.findById(eq("PROD-0001"))).thenReturn(Optional.of(saved));

        gateway.syncProduct(input);

        verify(categoryCodeResolver).resolve("PINTURAS");
        verify(jpaRepository).save(any(ProductEntity.class));
    }

    @Test
    @DisplayName("theFallbackCategoryCodeIsPersisted: no matching category -> CODFAM '00001'")
    void theFallbackCategoryCodeIsPersisted() {
        Product input = ProductMother.aValidProduct().withCategory("SIN FAMILIA").build();
        when(categoryCodeResolver.resolve(eq("SIN FAMILIA"))).thenReturn(CategoryCodeResolver.DEFAULT_CATEGORY_CODE);
        ProductEntity saved = ProductEntityMapper.toEntity(input, CategoryCodeResolver.DEFAULT_CATEGORY_CODE);
        when(jpaRepository.save(any(ProductEntity.class))).thenReturn(saved);
        when(jpaRepository.findById(eq("PROD-0001"))).thenReturn(Optional.of(saved));

        gateway.syncProduct(input);

        org.mockito.ArgumentCaptor<ProductEntity> captor =
                org.mockito.ArgumentCaptor.forClass(ProductEntity.class);
        verify(jpaRepository).save(captor.capture());
        assertThat(captor.getValue().getCodfam()).isEqualTo("00001");
    }

    @Test
    @DisplayName("theProductTypeDrivesThePersistedFlags: the entity carries SER / MATPRIM")
    void theProductTypeDrivesThePersistedFlags() {
        Product input = ProductMother.aValidProduct().withType(ProductType.SERVICE).build();
        when(categoryCodeResolver.resolve(eq("HERRAMIENTAS"))).thenReturn(CategoryCode.create("00007"));
        ProductEntity saved = ProductEntityMapper.toEntity(input, CategoryCode.create("00007"));
        when(jpaRepository.save(any(ProductEntity.class))).thenReturn(saved);
        when(jpaRepository.findById(eq("PROD-0001"))).thenReturn(Optional.of(saved));

        gateway.syncProduct(input);

        org.mockito.ArgumentCaptor<ProductEntity> captor =
                org.mockito.ArgumentCaptor.forClass(ProductEntity.class);
        verify(jpaRepository).save(captor.capture());
        assertThat(captor.getValue().isSer()).isTrue();
        assertThat(captor.getValue().isMatprim()).isFalse();
    }

    @Test
    @DisplayName("nothingIsPersistedWhenTheCategoryLookupFails: a DataAccessException aborts the write")
    void nothingIsPersistedWhenTheCategoryLookupFails() {
        Product input = ProductMother.aValidProduct().build();
        when(categoryCodeResolver.resolve(eq("HERRAMIENTAS")))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        Result<Product, TechnicalError> result = gateway.syncProduct(input);

        assertThat(result).isInstanceOf(Result.Error.class);
        verify(jpaRepository, never()).save(any(ProductEntity.class));
    }
}
