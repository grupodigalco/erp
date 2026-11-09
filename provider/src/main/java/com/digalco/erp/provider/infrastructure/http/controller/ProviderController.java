package com.digalco.erp.provider.infrastructure.http.controller;

import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.usecase.ProviderSyncError;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "provider", description = "Sincronización de proveedores con el ERP Externo")
@RestController
@RequestMapping("/api/providers")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class ProviderController {

    private static final Logger log = LoggerFactory.getLogger(ProviderController.class);

    private final SyncProviderUseCase syncProviderUseCase;

    public ProviderController(SyncProviderUseCase syncProviderUseCase) {
        this.syncProviderUseCase = syncProviderUseCase;
    }

    @Operation(
            summary = "Sincronizar proveedor",
            description = "Recibe los datos de un proveedor desde Datom y delega su creación o actualización en el ERP Externo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Proveedor sincronizado"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto: token de dominio desconocido (providerType, isoStatus) o campo obligatorio ausente",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "ERP Externo no disponible",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody ProviderDto dto) {
        // Log WITHOUT raw PII. The sanitizer masks VAT/email/phone fields
        // anywhere in the DTO tree.
        log.info("sync {}", LogSanitizer.sanitize(dto));
        return ResultMapper.toResponse(
                syncProviderUseCase.execute(dto),
                ProviderController::toHttpResponse,
                (ProviderDto synced) -> ResponseEntity.ok(synced));
    }

    private static ResponseEntity<?> toHttpResponse(ProviderSyncError error) {
        return switch (error) {
            case ProviderSyncError.MalformedPayload m ->
                    ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(new ErrorResponse("validation", m.message()));
            case ProviderSyncError.ValidationError v ->
                    ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                            .body(new ErrorResponse("validation", v.message()));
            case ProviderSyncError.TechnicalError t ->
                    ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(new ErrorResponse("technical_error", t.message()));
        };
    }
}
