package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteDeleteError;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.infrastructure.http.ResultMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "purchase", description = "Eliminación de albaranes de compra en el ERP Externo")
@RestController
@RequestMapping("/api/purchase-notes")
@ConditionalOnBean(ErpPurchaseNoteGateway.class)
public class PurchaseNoteDeleteController {

    private static final Logger log = LoggerFactory.getLogger(PurchaseNoteDeleteController.class);

    private final DeletePurchaseNoteUseCase deletePurchaseNoteUseCase;

    public PurchaseNoteDeleteController(DeletePurchaseNoteUseCase deletePurchaseNoteUseCase) {
        this.deletePurchaseNoteUseCase = deletePurchaseNoteUseCase;
    }

    @Operation(
            summary = "Eliminar albarán de compra",
            description = "Elimina del ERP Externo el albarán de compra identificado por su ejercicio y su número. "
                    + "La operación revalida el estado de facturación antes de borrar: un albarán ya facturado no se puede eliminar."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Albarán eliminado del ERP Externo"),
            @ApiResponse(responseCode = "400", description = "Ejercicio o número inválido"),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente o inválido"),
            @ApiResponse(responseCode = "404", description = "El albarán no existe en el ERP Externo"),
            @ApiResponse(responseCode = "409", description = "Albarán ya facturado en el ERP Externo"),
            @ApiResponse(responseCode = "422", description = "Error de validación de regla de negocio: el albarán no puede eliminarse por un dato inválido en el ERP Externo")
    })
    @DeleteMapping("/{exercise}/{number}")
    public ResponseEntity<?> delete(@PathVariable("exercise") int exercise, @PathVariable("number") int number) {
        log.info("delete exercise={} number={}", exercise, number);
        try {
            DeletePurchaseNoteCommand command = new DeletePurchaseNoteCommand(Exercise.create(exercise),
                    PurchaseNoteNumber.create(number));
            return ResultMapper.toResponse(
                    deletePurchaseNoteUseCase.execute(command),
                    PurchaseNoteDeleteController::toHttpResponse,
                    () -> ResponseEntity.noContent().build());
        } catch (PurchaseNoteAlreadyInvoicedException e) {
            return errorResponse(HttpStatus.CONFLICT, "already_invoiced", e.getMessage());
        } catch (InvalidExerciseException | IllegalArgumentException e) {
            return errorResponse(HttpStatus.BAD_REQUEST, "validation", e.getMessage());
        } catch (DomainException e) {
            return errorResponse(HttpStatus.UNPROCESSABLE_CONTENT, "validation", e.getMessage());
        }
    }

    private static ResponseEntity<?> toHttpResponse(PurchaseNoteDeleteError error) {
        return switch (error) {
            case PurchaseNoteDeleteError.NotFound e -> errorResponse(HttpStatus.NOT_FOUND,
                    "not_found",
                    "Purchase note '" + e.id().exercise().value() + "/" + e.id().number().value()
                            + "' not found in the external ERP");
            case PurchaseNoteDeleteError.AlreadyInvoiced e -> errorResponse(HttpStatus.CONFLICT,
                    "already_invoiced",
                    new PurchaseNoteAlreadyInvoicedException(e.id().exercise(), e.id().number()).getMessage());
        };
    }

    private static ResponseEntity<Map<String, Object>> errorResponse(HttpStatus status, String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
