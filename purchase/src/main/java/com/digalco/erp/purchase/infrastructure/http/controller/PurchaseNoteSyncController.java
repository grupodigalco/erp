package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.infrastructure.http.dto.PurchaseNoteRequest;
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
                    + "La respuesta es el propio albarán rehidratado desde el ERP Externo, con el estado realmente persistido."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Albarán sincronizado: el documento rehidratado desde el ERP Externo, con el estado persistido"),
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
        // The controller does not translate exceptions: the canonical taxonomy of the domain is
        // rendered by the global handler of the bridge.
        PurchaseNoteDto note = syncPurchaseNoteUseCase.execute(request.toCommand());
        return ResponseEntity.ok(note);
    }
}
