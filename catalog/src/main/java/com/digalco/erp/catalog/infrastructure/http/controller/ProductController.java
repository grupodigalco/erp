package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.usecase.ErrorSincronizacion;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.shared.infrastructure.http.ResultMapper;
import com.digalco.erp.shared.infrastructure.util.LogSanitizer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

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
            @ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio"),
            @ApiResponse(responseCode = "503", description = "ERP Externo no disponible")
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

    private static ResponseEntity<?> toHttpResponse(ErrorSincronizacion error) {
        return switch (error) {
            case ErrorSincronizacion.ValidationError v -> validationErrorResponse(v.message());
            case ErrorSincronizacion.NotFound n -> ResponseEntity.notFound().build();
            case ErrorSincronizacion.TechnicalError t -> ResponseEntity.status(503).build();
        };
    }

    private static ResponseEntity<Map<String, Object>> validationErrorResponse(String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "validation");
        body.put("message", message);
        return ResponseEntity.status(422).body(body);
    }
}
