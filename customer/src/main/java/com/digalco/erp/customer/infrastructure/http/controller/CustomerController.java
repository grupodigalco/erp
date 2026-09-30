package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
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

/**
 * Inbound HTTP entry point for the customer sync flow.
 * <p>
 * Thin transport layer: delegates to {@link SyncCustomerUseCase} and
 * converts the {@link com.digalco.erp.shared.result.Result} via the
 * generic {@link ResultMapper}, supplying a module-specific error mapper
 * for {@link ErrorSincronizacion} branches.
 * <p>
 * PII (VAT, email, phone) is masked through {@link LogSanitizer#sanitize(Object)}
 * before it reaches SLF4J so no raw PII ever lands in the log stream.
 * <p>
 * Validation runs at the boundary via {@code @Valid}; payloads missing
 * required nested DTOs are rejected with HTTP 400 before the use case
 * is invoked. The controller itself has no business logic — that lives
 * in {@code application/usecase}.
 */
@Tag(name = "customer", description = "Sincronización de clientes con el ERP Externo")
@RestController
@RequestMapping("/api/customers")
@ConditionalOnBean(ErpCustomerGateway.class)
public class CustomerController {

    private static final Logger log = LoggerFactory.getLogger(CustomerController.class);

    private final SyncCustomerUseCase syncCustomerUseCase;

    public CustomerController(SyncCustomerUseCase syncCustomerUseCase) {
        this.syncCustomerUseCase = syncCustomerUseCase;
    }

    @Operation(
            summary = "Sincronizar cliente",
            description = "Recibe los datos de un cliente desde Datom y delega su creación o actualización en el ERP Externo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cliente sincronizado"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto"),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio"),
            @ApiResponse(responseCode = "503", description = "ERP Externo no disponible")
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody CustomerDto dto) {
        // Log WITHOUT raw PII. The sanitizer masks VAT/email/phone fields
        // anywhere in the DTO tree.
        log.info("sync {}", LogSanitizer.sanitize(dto));
        return ResultMapper.toResponse(
                syncCustomerUseCase.execute(dto),
                CustomerController::toHttpResponse,
                () -> ResponseEntity.ok(dto));
    }

    /**
     * Translate an {@link ErrorSincronizacion} branch to its HTTP response.
     * Lives here (not in {@code app/}) so the {@code customer} module does
     * not have to depend on {@code app/} and break the dependency cycle.
     */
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