package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.usecase.ProductSyncError;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import com.digalco.erp.shared.infrastructure.http.ResultMapper;
import com.digalco.erp.shared.infrastructure.util.LogSanitizer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "catalog", description = "Sincronización de productos con el ERP Externo")
@RestController
@RequestMapping("/api/products")
@ConditionalOnBean(ErpCatalogGateway.class)
public class ProductController {

    private static final Logger log = LoggerFactory.getLogger(ProductController.class);

    private final SyncProductUseCase syncProductUseCase;

    public ProductController(SyncProductUseCase syncProductUseCase) {
        this.syncProductUseCase = syncProductUseCase;
    }

    @Operation(
            summary = "Sincronizar producto",
            description = "Recibe los datos de un producto desde Datom y delega su creación o actualización en el ERP Externo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto sincronizado"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto"),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "ERP Externo no disponible",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody ProductDto dto) {
        // Log WITHOUT raw PII. The sanitizer masks VAT/email/phone fields
        // anywhere in the DTO tree.
        log.info("sync {}", LogSanitizer.sanitize(dto));
        return ResultMapper.toResponse(
                syncProductUseCase.execute(dto),
                ProductController::toHttpResponse,
                (ProductDto synced) -> ResponseEntity.ok(synced));
    }

    private static ResponseEntity<?> toHttpResponse(ProductSyncError error) {
        return switch (error) {
            case ProductSyncError.ValidationError v ->
                    ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                            .body(new ErrorResponse("validation", v.message()));
            case ProductSyncError.TechnicalError t ->
                    ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(new ErrorResponse("technical_error", t.message()));
        };
    }
}
