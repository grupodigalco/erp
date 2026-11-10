package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteNotFoundException;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "sales", description = "Eliminación de albaranes de venta en el ERP Externo")
@RestController
@RequestMapping("/api/sales-notes")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class SalesNoteDeleteController {

    private static final Logger log = LoggerFactory.getLogger(SalesNoteDeleteController.class);

    private final DeleteSalesNoteUseCase deleteSalesNoteUseCase;

    public SalesNoteDeleteController(DeleteSalesNoteUseCase deleteSalesNoteUseCase) {
        this.deleteSalesNoteUseCase = deleteSalesNoteUseCase;
    }

    @Operation(
            summary = "Eliminar albarán de venta",
            description = "Elimina del ERP Externo el albarán de venta identificado por su ejercicio y número. "
                    + "La operación revalida el estado de facturación antes de borrar: un albarán ya facturado no se puede eliminar."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Albarán eliminado del ERP Externo"),
            @ApiResponse(responseCode = "400", description = "Ejercicio o número inválido",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "404", description = "El albarán no existe en el ERP Externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Albarán ya facturado en el ERP Externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el albarán no puede eliminarse por un dato inválido en el ERP Externo",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Fallo técnico del ERP Externo: la operación no se pudo completar por un error técnico",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{exercise}/{number}")
    public ResponseEntity<?> delete(@PathVariable("exercise") int exercise, @PathVariable("number") int number) {
        log.info("delete exercise={} number={}", exercise, number);
        try {
            deleteSalesNoteUseCase.execute(SalesNoteId.create(Exercise.create(exercise), NoteNumber.create(number)));
            return ResponseEntity.noContent().build();
        } catch (SalesNoteAlreadyInvoicedException e) {
            return errorResponse(HttpStatus.CONFLICT, "already_invoiced", e.getMessage());
        } catch (SalesNoteNotFoundException e) {
            return errorResponse(HttpStatus.NOT_FOUND, "not_found", e.getMessage());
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
