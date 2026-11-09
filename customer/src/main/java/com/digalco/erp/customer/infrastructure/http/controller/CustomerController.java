package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.CustomerSyncError;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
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
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "ERP Externo no disponible",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody CustomerDto dto) {
        // Log WITHOUT raw PII. The sanitizer masks VAT/email/phone fields
        // anywhere in the DTO tree.
        log.info("sync {}", LogSanitizer.sanitize(dto));
        return ResultMapper.toResponse(
                syncCustomerUseCase.execute(dto),
                CustomerController::toHttpResponse,
                (CustomerDto synced) -> ResponseEntity.ok(synced));
    }

    private static ResponseEntity<?> toHttpResponse(CustomerSyncError error) {
        return switch (error) {
            case CustomerSyncError.ValidationError v ->
                    ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                            .body(new ErrorResponse("validation", v.message()));
            case CustomerSyncError.TechnicalError t ->
                    ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(new ErrorResponse("technical_error", t.message()));
        };
    }
}
