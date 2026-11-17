package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.catalog.infrastructure.erp.wingest.gateway.WingestCatalogGateway;
import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ProductController.sync — the reload after the save that finds no row (full chain)")
class ProductTechnicalFailureTest {

    private ProductController controller;

    @BeforeEach
    void setUp() {
        WingestProductJpaRepository repository = mock(WingestProductJpaRepository.class);
        // The row is written, but the reload finds no row: the UPSERT left nothing behind.
        when(repository.findById(anyString())).thenReturn(Optional.empty());

        CategoryCodeResolver categoryCodeResolver = mock(CategoryCodeResolver.class);
        when(categoryCodeResolver.resolve(anyString())).thenReturn(CategoryCode.create("00007"));

        controller = new ProductController(new SyncProductUseCase(
                new WingestCatalogGateway(categoryCodeResolver, repository)));
    }

    @Test
    @DisplayName("The reload after the save that finds no row answers 503 technical_error with the canonical message")
    void reloadAfterSaveFindsNoRow_returns503TechnicalError() {
        ResponseEntity<?> response = controller.sync(validDto());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isInstanceOf(ErrorResponse.class);
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(body.error()).isEqualTo("technical_error");
        assertThat(body.message())
                .contains("persistence_failure")
                .contains("missing after save");
    }

    // --- DTO fixture --------------------------------------------------------

    private static ProductDto validDto() {
        return new ProductDto(
                "PROD-0001", "Taladro percutor 800W", "Taladro profesional",
                24, false, "Stock en almacén", "HERRAMIENTAS", "CATALOG", true, "1", "STANDARD");
    }
}
