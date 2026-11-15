package com.digalco.erp.purchase.infrastructure.http.controller;

import com.digalco.erp.purchase.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.gateway.WingestPurchaseNoteGateway;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.purchase.infrastructure.http.dto.PurchaseNoteLineRequest;
import com.digalco.erp.purchase.infrastructure.http.dto.PurchaseNoteRequest;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("PurchaseNoteSyncController.sync — a technical failure of the ERP reaches the HTTP boundary")
class PurchaseNoteTechnicalFailureTest {

    private PurchaseNoteSyncController controller;

    private GlobalExceptionHandler exceptionHandler;

    @BeforeEach
    void setUp() {
        WingestPurchaseNoteJpaRepository headerRepository = mock(WingestPurchaseNoteJpaRepository.class);
        WingestPurchaseNoteLineJpaRepository lineRepository = mock(WingestPurchaseNoteLineJpaRepository.class);
        WingestCounterService counterService = mock(WingestCounterService.class);

        // The reload after the UPSERT finds no row: the write path leaves no row behind, so the
        // adapter cannot rehydrate the note it just persisted.
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(anyString(), anyInt(), anyInt()))
                .thenReturn(Optional.empty());
        // A note without billing status is a note that is not invoiced.
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(anyString(), anyInt(), anyInt()))
                .thenReturn(Optional.empty());
        when(headerRepository.saveAndFlush(any(PurchaseNoteEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(lineRepository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<PurchaseNoteLineEntity> argument = invocation.getArgument(0);
            List<PurchaseNoteLineEntity> entities = new ArrayList<>();
            argument.forEach(entities::add);
            return entities;
        });
        // The counter hands back a consecutive block of the size the adapter asks for.
        when(counterService.nextValue(any(TechnicalSequenceKey.class), anyString())).thenReturn(777L);
        when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString()))
                .thenAnswer(invocation -> LongStream.rangeClosed(1L, invocation.<Integer>getArgument(1))
                        .boxed().toList());

        ErpPurchaseProviderReferenceGateway providerReference = mock(ErpPurchaseProviderReferenceGateway.class);
        when(providerReference.existsProvider(any(Code.class))).thenReturn(true);
        ErpPurchasePaymentMethodReferenceGateway paymentMethodReference =
                mock(ErpPurchasePaymentMethodReferenceGateway.class);
        when(paymentMethodReference.resolve(any())).thenReturn(
                new PaymentMethodProjection("C1", "Contado", false));
        ErpPurchaseProductReferenceGateway productReference = mock(ErpPurchaseProductReferenceGateway.class);
        when(productReference.existsProduct(any(ProductSku.class))).thenReturn(true);

        SyncPurchaseNoteUseCase useCase = new SyncPurchaseNoteUseCase(
                new WingestPurchaseNoteGateway(headerRepository, lineRepository, counterService),
                providerReference,
                paymentMethodReference,
                productReference,
                new PurchaseNoteDtoMapper());

        controller = new PurchaseNoteSyncController(useCase);
        exceptionHandler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("A reload after the save that finds no row returns 503 with the canonical technical error")
    void reloadAfterSaveFindsNoRow_returns503TechnicalError() {
        ResponseEntity<?> response = syncThroughTheHttpBoundary();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isInstanceOf(ErrorResponse.class);
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(body.error()).isEqualTo("technical_error");
        assertThat(body.message())
                .contains("persistence_failure")
                .contains("missing after save");
    }

    // The controller does not translate exceptions: the failure leaves the controller and the
    // global handler of the bridge renders the canonical error contract.
    private ResponseEntity<?> syncThroughTheHttpBoundary() {
        try {
            return controller.sync(aValidRequest());
        } catch (TechnicalFailureException ex) {
            return exceptionHandler.handleTechnicalFailure(ex, anHttpRequest());
        }
    }

    private HttpServletRequest anHttpRequest() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/purchase-notes/sync");
        return request;
    }

    // A coherent purchase note: one line, one VAT bracket, no withholding.
    private static PurchaseNoteRequest aValidRequest() {
        return new PurchaseNoteRequest(
                2026,
                "MAIN",
                42,
                new PurchaseNoteRequest.DatesRequest(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5),
                        LocalDate.of(2026, 2, 25)),
                new PurchaseNoteRequest.ReferencesRequest(null, null, null),
                new PurchaseNoteRequest.ProviderRequest(42, "Proveedor Uno"),
                null,
                new PurchaseNoteRequest.PaymentMethodRequest("Contado", null, null),
                null,
                new PurchaseNoteRequest.TaxConfigurationRequest("R1", "NONE",
                        List.of(new PurchaseNoteRequest.VatRateRequest("STANDARD", new BigDecimal("21.00"))), null),
                new PurchaseNoteRequest.TotalsRequest(new BigDecimal("30.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("36.30"),
                        List.of(new PurchaseNoteRequest.BreakdownLineRequest("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("30.00"), new BigDecimal("6.30"), new BigDecimal("36.30")))),
                null,
                new PurchaseNoteRequest.ObservationsRequest(null, null),
                new PurchaseNoteRequest.CurrencyRequest("EUR", new BigDecimal("1.000000")),
                List.of(new PurchaseNoteLineRequest(
                        1,
                        "ART-1",
                        "Materia prima",
                        new BigDecimal("1.500"),
                        new BigDecimal("2.000"),
                        -1,
                        new PurchaseNoteLineRequest.PricingRequest(new BigDecimal("10.00"),
                                new BigDecimal("15.00"),
                                new PurchaseNoteLineRequest.DiscountRequest("NONE", null, null)),
                        new PurchaseNoteLineRequest.TaxInfoRequest("STANDARD", new BigDecimal("21.00")),
                        List.of(),
                        List.of())));
    }
}
