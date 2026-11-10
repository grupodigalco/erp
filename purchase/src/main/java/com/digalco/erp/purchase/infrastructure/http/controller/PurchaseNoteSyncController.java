package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.infrastructure.http.dto.PurchaseNoteRequest;
import com.digalco.erp.purchase.infrastructure.http.dto.SyncPurchaseNoteResponse;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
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

@Tag(name = "purchase", description = "Sincronización de albaranes de compra con el ERP Externo")
@RestController
@RequestMapping("/api/purchase-notes")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class PurchaseNoteSyncController {

    private static final Logger log = LoggerFactory.getLogger(PurchaseNoteSyncController.class);

    private final SyncPurchaseNoteUseCase syncPurchaseNoteUseCase;

    public PurchaseNoteSyncController(SyncPurchaseNoteUseCase syncPurchaseNoteUseCase) {
        this.syncPurchaseNoteUseCase = syncPurchaseNoteUseCase;
    }

    @Operation(
            summary = "Sincronizar albarán de compra",
            description = "Recibe los datos de un albarán de compra desde Datom y delega su creación o actualización en el ERP Externo. "
                    + "La respuesta es la identidad del albarán realmente persistido, con su ejercicio y su número."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Albarán sincronizado: el ejercicio y el número del albarán persistido"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "409", description = "Albarán ya facturado en el ERP Externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el proveedor del albarán no existe en el ERP Externo (provider_not_found), la forma de pago no existe en el ERP Externo (payment_method_not_found), algún producto de las líneas del albarán no existe en el ERP Externo (product_not_found) u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody PurchaseNoteRequest request) {
        log.info("sync {}", LogSanitizer.sanitize(request));
        try {
            return ResultMapper.toResponse(
                    syncPurchaseNoteUseCase.execute(request.toCommand()),
                    PurchaseNoteSyncController::toHttpResponse,
                    (PurchaseNoteId id) -> ResponseEntity.ok(
                            new SyncPurchaseNoteResponse(id.exercise().value(), id.number().value())));
        } catch (PurchaseNoteAlreadyInvoicedException e) {
            return errorResponse(HttpStatus.CONFLICT, "already_invoiced", e.getMessage());
        } catch (MalformedPayloadException e) {
            return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
        } catch (TechnicalFailureException e) {
            // A technical failure is not a business rule: it never maps to 422.
            return errorResponse(HttpStatus.SERVICE_UNAVAILABLE, "technical_error", e.getMessage());
        } catch (DomainException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
        }
    }

    private static ResponseEntity<?> toHttpResponse(PurchaseNoteSyncError error) {
        return switch (error) {
            case PurchaseNoteSyncError.AlreadyInvoiced e -> errorResponse(HttpStatus.CONFLICT,
                    "already_invoiced",
                    new PurchaseNoteAlreadyInvoicedException(e.id().exercise(), e.id().number()).getMessage());
            case PurchaseNoteSyncError.ProviderNotFound e -> errorResponse(HttpStatus.UNPROCESSABLE_CONTENT,
                    "provider_not_found",
                    "Provider " + e.providerCode().value() + " not found in the external ERP");
            case PurchaseNoteSyncError.PaymentMethodNotFound e -> errorResponse(HttpStatus.UNPROCESSABLE_CONTENT,
                    "payment_method_not_found",
                    "Payment method " + e.paymentMethodCode().value() + " not found in the external ERP");
            case PurchaseNoteSyncError.ProductNotFound e -> errorResponse(HttpStatus.UNPROCESSABLE_CONTENT,
                    "product_not_found",
                    "Product " + e.productCode() + " not found in the external ERP");
            case PurchaseNoteSyncError.MalformedPayload e -> errorResponse(HttpStatus.BAD_REQUEST,
                    "validation",
                    e.message());
            case PurchaseNoteSyncError.DomainValidationError e -> errorResponse(HttpStatus.UNPROCESSABLE_CONTENT,
                    "validation",
                    e.message());
        };
    }

    private static ResponseEntity<ErrorResponse> errorResponse(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(error, message));
    }
}
