package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteCustomerNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteProductNotFoundException;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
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

@Tag(name = "sales", description = "Sincronización de albaranes de venta con el ERP Externo")
@RestController
@RequestMapping("/api/sales-notes")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class SalesNoteSyncController {

    private static final Logger log = LoggerFactory.getLogger(SalesNoteSyncController.class);

    private final SyncSalesNoteUseCase syncSalesNoteUseCase;

    public SalesNoteSyncController(SyncSalesNoteUseCase syncSalesNoteUseCase) {
        this.syncSalesNoteUseCase = syncSalesNoteUseCase;
    }

    @Operation(
            summary = "Sincronizar albarán de venta",
            description = "Recibe los datos de un albarán de venta desde Datom y delega su creación o actualización en el ERP Externo. "
                    + "La respuesta es el propio albarán rehidratado desde el ERP Externo, con el estado realmente persistido."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Albarán sincronizado: el documento rehidratado desde el ERP Externo, con el estado persistido"),
            @ApiResponse(responseCode = "400", description = "Payload inválido o incompleto",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "409", description = "Albarán ya facturado en el ERP Externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el cliente del albarán no existe en el ERP Externo (customer_not_found), la forma de pago no existe en el ERP Externo (payment_method_not_found), algún producto de las líneas del albarán no existe en el ERP Externo (product_not_found) u otro dato del albarán es inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/sync")
    public ResponseEntity<?> sync(@Valid @RequestBody SalesNoteDto dto) {
        log.info("sync {}", LogSanitizer.sanitize(dto));
        try {
            return ResponseEntity.ok(syncSalesNoteUseCase.execute(dto));
        } catch (SalesNoteAlreadyInvoicedException e) {
            return errorResponse(HttpStatus.CONFLICT, "already_invoiced", e.getMessage());
        } catch (SalesNoteCustomerNotFoundException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "customer_not_found", e.getMessage());
        } catch (SalesNotePaymentMethodNotFoundException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "payment_method_not_found", e.getMessage());
        } catch (SalesNoteProductNotFoundException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "product_not_found", e.getMessage());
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
