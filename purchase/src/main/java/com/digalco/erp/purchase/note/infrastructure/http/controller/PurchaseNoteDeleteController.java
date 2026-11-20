package com.digalco.erp.purchase.note.infrastructure.http.controller;

import com.digalco.erp.purchase.note.application.usecase.DeletePurchaseNoteUseCase;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "purchase", description = "Eliminación de albaranes de compra en el ERP Externo")
@RestController
@RequestMapping("/api/purchase-notes")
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
    public ResponseEntity<?> delete(
            @Parameter(description = "Ejercicio fiscal del albarán de compra", example = "2026")
            @PathVariable("exercise") int exercise,
            @Parameter(description = "Número del albarán de compra", example = "42")
            @PathVariable("number") int number) {
        log.info("delete exercise={} number={}", exercise, number);
        // The controller does not translate exceptions: the canonical taxonomy of the domain is
        // rendered by the global handler of the bridge.
        deletePurchaseNoteUseCase.execute(PurchaseNoteId.create(Exercise.create(exercise), NoteNumber.create(number)));
        return ResponseEntity.noContent().build();
    }
}
