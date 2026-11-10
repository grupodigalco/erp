package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.infrastructure.http.dto.AuditPurchaseNoteBatchRequest;
import com.digalco.erp.purchase.infrastructure.http.dto.PurchaseNoteRequest;
import com.digalco.erp.purchase.infrastructure.http.dto.BatchAuditResponse;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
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

@Tag(name = "purchase", description = "Auditoría de consistencia de albaranes de compra con el ERP Externo")
@RestController
@RequestMapping("/api/purchase-notes")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class PurchaseNoteAuditController {

    private static final Logger log = LoggerFactory.getLogger(PurchaseNoteAuditController.class);

    private final AuditPurchaseNoteUseCase auditPurchaseNoteUseCase;

    private final AuditPurchaseNoteBatchUseCase auditPurchaseNoteBatchUseCase;

    public PurchaseNoteAuditController(AuditPurchaseNoteUseCase auditPurchaseNoteUseCase,
                                       AuditPurchaseNoteBatchUseCase auditPurchaseNoteBatchUseCase) {
        this.auditPurchaseNoteUseCase = auditPurchaseNoteUseCase;
        this.auditPurchaseNoteBatchUseCase = auditPurchaseNoteBatchUseCase;
    }

    @Operation(
            summary = "Auditar la consistencia de un albarán de compra",
            description = "Compara el albarán de compra que Datom envía contra el que el ERP Externo tiene, columna a columna. "
                    + "La respuesta es el informe de discrepancias: un albarán ausente en el ERP Externo es un informe con "
                    + "NOTE_MISSING_IN_ERP, no un error."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Informe de discrepancias del albarán, con o sin discrepancias",
                    content = @Content(schema = @Schema(implementation = PurchaseNoteAuditReport.class))),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el ejercicio o el número del albarán son inválidos u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/audit")
    public ResponseEntity<?> audit(@Valid @RequestBody PurchaseNoteRequest request) {
        log.info("audit {}", LogSanitizer.sanitize(request));
        try {
            return ResponseEntity.ok(auditPurchaseNoteUseCase.execute(request.toCommand()));
        } catch (MalformedPayloadException | IllegalArgumentException e) {
            return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
        } catch (TechnicalFailureException e) {
            // A technical failure is not a business rule: it never maps to 422.
            return errorResponse(HttpStatus.SERVICE_UNAVAILABLE, "technical_error", e.getMessage());
        } catch (DomainException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
        }
    }

    @Operation(
            summary = "Auditar la consistencia de un lote de albaranes de compra",
            description = "Compara contra el ERP Externo los albaranes de compra que Datom envía dentro de un rango de "
                    + "fechas de emisión, y además informa de los albaranes que el ERP Externo tiene en el rango y que "
                    + "Datom no envió. La respuesta es el informe agregado del lote: un albarán ausente en el ERP Externo "
                    + "es un informe con NOTE_MISSING_IN_ERP, no un error."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Informe de discrepancias del lote, con o sin discrepancias",
                    content = @Content(schema = @Schema(implementation = BatchAuditResponse.class))),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto, o rango de fechas inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el ejercicio o el número del albarán son inválidos u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/audit/batch")
    public ResponseEntity<?> auditBatch(@Valid @RequestBody AuditPurchaseNoteBatchRequest request) {
        log.info("auditBatch startDate={} endDate={}", request.startDate(), request.endDate());
        try {
            return ResponseEntity.ok(BatchAuditResponse.from(auditPurchaseNoteBatchUseCase.execute(request.toCommand())));
        } catch (MalformedPayloadException | IllegalArgumentException e) {
            return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
        } catch (TechnicalFailureException e) {
            // A technical failure is not a business rule: it never maps to 422.
            return errorResponse(HttpStatus.SERVICE_UNAVAILABLE, "technical_error", e.getMessage());
        } catch (DomainException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
        }
    }

    private static ResponseEntity<ErrorResponse> errorResponse(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(error, message));
    }
}
