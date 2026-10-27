package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.ports.TechnicalError;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SyncProductUseCaseImpl (orquestación)")
class SyncProductUseCaseImplTest {

    private ErpCatalogGateway gateway;
    private SyncProductUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        gateway = mock(ErpCatalogGateway.class);
        useCase = new SyncProductUseCaseImpl(gateway);
    }

    // --- DTO fixtures ------------------------------------------------------

    private static ProductDto validDto() {
        return new ProductDto(
                "PROD-0001", "Taladro percutor 800W", "Taladro profesional",
                24, false, "Stock en almacén", "HERRAMIENTAS", "CATALOGO", true, "1", "N");
    }

    private static ProductDto dtoWithUnknownVatType() {
        return new ProductDto(
                "PROD-0001", "Taladro percutor 800W", "Taladro profesional",
                24, false, "Stock en almacén", "HERRAMIENTAS", "CATALOGO", true, "1", "X");
    }

    private static ProductDto dtoWithUnknownType() {
        return new ProductDto(
                "PROD-0001", "Taladro percutor 800W", "Taladro profesional",
                24, false, "Stock en almacén", "HERRAMIENTAS", "NO_EXISTE", true, "1", "N");
    }

    private void stubGatewayOk() {
        when(gateway.syncProduct(any(Product.class)))
                .thenAnswer(inv -> new Result.Ok<>(inv.getArgument(0)));
    }

    // --- Scenarios ---------------------------------------------------------

    @Nested
    @DisplayName("happy path")
    class HappyPath {

        @Test
        @DisplayName("producto válido + gateway Ok → Ok(dto) rehidratado")
        void validProduct_returnsOkDto() {
            stubGatewayOk();

            Result<ProductDto, ErrorSincronizacion> result = useCase.execute(validDto());

            assertThat(result).isInstanceOf(Result.Ok.class);
            ProductDto returned = ((Result.Ok<ProductDto, ErrorSincronizacion>) result).value();
            assertThat(returned.sku()).isEqualTo("PROD-0001");
            assertThat(returned.name()).isEqualTo("Taladro percutor 800W");
            assertThat(returned.warrantyDays()).isEqualTo(24);
            assertThat(returned.type()).isEqualTo("CATALOGO");
            assertThat(returned.vatType()).isEqualTo("N");
        }

        @Test
        @DisplayName("el gateway se invoca exactamente una vez con el producto mapeado")
        void gateway_isInvokedOnceWithMappedProduct() {
            stubGatewayOk();

            useCase.execute(validDto());

            ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
            verify(gateway, times(1)).syncProduct(captor.capture());
            Product sent = captor.getValue();
            assertThat(sent.sku().value()).isEqualTo("PROD-0001");
            assertThat(sent.category().value()).isEqualTo("HERRAMIENTAS");
            assertThat(sent.serialTracked()).isTrue();
        }
    }

    @Nested
    @DisplayName("DomainException handling (DTO → Domain mapping)")
    class DomainExceptionHandling {

        @Test
        @DisplayName("tipo de IVA desconocido → ValidationError; el gateway nunca se invoca")
        void unknownVatType_becomesValidationErrorAndSkipsGateway() {
            Result<ProductDto, ErrorSincronizacion> result = useCase.execute(dtoWithUnknownVatType());

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<ProductDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("Invalid product vat type");
            verify(gateway, never()).syncProduct(any());
        }

        @Test
        @DisplayName("tipo de producto desconocido → ValidationError; el gateway nunca se invoca")
        void unknownType_becomesValidationErrorAndSkipsGateway() {
            Result<ProductDto, ErrorSincronizacion> result = useCase.execute(dtoWithUnknownType());

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<ProductDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message())
                    .contains("Invalid product type");
            verify(gateway, never()).syncProduct(any());
        }
    }

    @Nested
    @DisplayName("null DTO")
    class NullDto {

        @Test
        @DisplayName("DTO null → ValidationError; el gateway nunca se invoca")
        void nullDto_becomesValidationErrorAndSkipsGateway() {
            Result<ProductDto, ErrorSincronizacion> result = useCase.execute(null);

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<ProductDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) cause).message()).isNotBlank();
            verify(gateway, never()).syncProduct(any());
        }
    }

    @Nested
    @DisplayName("persistence failure → ErrorSincronizacion.TechnicalError")
    class PersistenceFailure {

        @Test
        @DisplayName("gateway devuelve Error(PersistenceFailure) → TechnicalError con el mensaje verbatim")
        void persistenceFailure_wrappedAsTechnicalError() {
            when(gateway.syncProduct(any(Product.class)))
                    .thenReturn(new Result.Error<>(
                            new TechnicalError.PersistenceFailure("constraint violation: duplicate key")));

            Result<ProductDto, ErrorSincronizacion> result = useCase.execute(validDto());

            assertThat(result).isInstanceOf(Result.Error.class);
            ErrorSincronizacion cause =
                    ((Result.Error<ProductDto, ErrorSincronizacion>) result).cause();
            assertThat(cause).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) cause).message())
                    .isEqualTo("constraint violation: duplicate key");
        }
    }
}
