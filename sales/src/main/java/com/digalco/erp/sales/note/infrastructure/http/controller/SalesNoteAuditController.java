package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditBatchRequestDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteAuditBatchResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteBatchUseCase;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodNotFoundException;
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

@Tag(name = "sales", description = "Auditoría de consistencia de albaranes de venta con el ERP Externo")
@RestController
@RequestMapping("/api/sales-notes")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class SalesNoteAuditController {

    private static final Logger log = LoggerFactory.getLogger(SalesNoteAuditController.class);

    private final AuditSalesNoteUseCase auditSalesNoteUseCase;

    private final AuditSalesNoteBatchUseCase auditSalesNoteBatchUseCase;

    public SalesNoteAuditController(AuditSalesNoteUseCase auditSalesNoteUseCase,
                                    AuditSalesNoteBatchUseCase auditSalesNoteBatchUseCase) {
        this.auditSalesNoteUseCase = auditSalesNoteUseCase;
        this.auditSalesNoteBatchUseCase = auditSalesNoteBatchUseCase;
    }

    @Operation(
            summary = "Auditar la consistencia de un albarán de venta",
            description = "Compara el albarán de venta que Datom envía contra el que el ERP Externo tiene, columna a columna. "
                    + "La respuesta es el informe de discrepancias: un albarán ausente en el ERP Externo es un informe con "
                    + "NOTE_MISSING_IN_ERP, no un error."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Informe de discrepancias del albarán, con o sin discrepancias"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el ejercicio o el número del albarán son inválidos, la forma de pago no existe en el ERP Externo (payment_method_not_found) u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/audit")
    public ResponseEntity<?> audit(@Valid @RequestBody SalesNoteDto dto) {
        log.info("audit {}", LogSanitizer.sanitize(dto));
        try {
            return ResponseEntity.ok(auditSalesNoteUseCase.execute(dto));
        } catch (SalesNotePaymentMethodNotFoundException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "payment_method_not_found", e.getMessage());
        } catch (MalformedPayloadException e) {
            return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
        } catch (TechnicalFailureException e) {
            // A technical failure is not a business rule: it never maps to 422.
            return errorResponse(HttpStatus.SERVICE_UNAVAILABLE, "technical_error", e.getMessage());
        } catch (DomainException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
        }
    }

    @Operation(
            summary = "Auditar la consistencia de un lote de albaranes de venta",
            description = "Audita cada albarán que Datom ha enviado dentro de un rango de fechas de emisión y añade las notas "
                    + "que el ERP Externo tiene dentro del rango y que Datom no envió. La respuesta es el informe agregado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Informe de discrepancias del lote, con o sin discrepancias"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el rango de fechas es inválido, el ejercicio o el número de un albarán son inválidos, la forma de pago no existe en el ERP Externo (payment_method_not_found) u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/audit/batch")
    public ResponseEntity<?> auditBatch(@Valid @RequestBody SalesNoteAuditBatchRequestDto request) {
        log.info("auditBatch from={} to={}", request.from(), request.to());
        try {
            return ResponseEntity.ok(auditSalesNoteBatchUseCase.execute(request));
        } catch (SalesNotePaymentMethodNotFoundException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "payment_method_not_found", e.getMessage());
        } catch (MalformedPayloadException e) {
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
