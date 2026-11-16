package com.digalco.erp.sales.note.infrastructure.http.controller;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodResolver;
import com.digalco.erp.sales.note.application.usecase.SalesNotePostalCodeResolver;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import com.digalco.erp.shared.infrastructure.http.ErrorResponse;
import com.digalco.erp.shared.infrastructure.http.GlobalExceptionHandler;
import com.digalco.erp.shared.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("SalesNoteSyncController.sync — the reload after the save that finds no row (full chain)")
class SalesNoteTechnicalFailureTest {

    // The channel, the two digit exercise and the number are the natural key of the row in
    // Wingest (ADR-037).
    private static final String CHANNEL = "B";

    private static final int STORED_EXERCISE = 26;

    private static final int NOTE_NUMBER = 42;

    private static final int CUSTOMER_CODE = 1001;

    private static final String PAYMENT_METHOD_NAME = "Transfer";

    private static final String PAYMENT_METHOD_CODE = "30";

    private static final String SKU = "000100440";

    private final WingestSalesNoteJpaRepository headerRepository = mock(WingestSalesNoteJpaRepository.class);

    private final WingestSalesNoteLineJpaRepository lineRepository = mock(WingestSalesNoteLineJpaRepository.class);

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    private final LocateCustomerUseCase locateCustomerUseCase = mock(LocateCustomerUseCase.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final LocateProductUseCase locateProductUseCase = mock(LocateProductUseCase.class);

    private final LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);

    private final HttpServletRequest request = mock(HttpServletRequest.class);

    private final GlobalExceptionHandler httpEdge = new GlobalExceptionHandler();

    private SalesNoteSyncController controller;

    @BeforeEach
    void setUp() {
        // The note does not exist in the external ERP yet, so the sync takes the creation path.
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.empty());
        // The header is written, but the reload finds no row: the UPSERT left nothing behind.
        when(headerRepository.saveAndFlush(any(SalesNoteEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.empty());
        // The counter hands back a consecutive block of the size the adapter asks for.
        lenient().when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString()))
                .thenAnswer(invocation -> LongStream.rangeClosed(1L, invocation.<Integer>getArgument(1))
                        .boxed().toList());
        lenient().when(counterService.nextValue(any(TechnicalSequenceKey.class), anyString())).thenReturn(777L);
        // The customer and the product of the note exist in the external ERP.
        when(locateCustomerUseCase.locate(any()))
                .thenReturn(Optional.of(new CustomerReferenceProjection(CUSTOMER_CODE, "Cliente Uno S.L.")));
        when(locateProductUseCase.existsBySku(any())).thenReturn(true);
        when(locatePaymentMethodUseCase.locate(anyString()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection(PAYMENT_METHOD_CODE, PAYMENT_METHOD_NAME, false)));
        // The note carries no delivery address, so the postal code catalogue is never consulted.
        lenient().when(locatePostalCodeUseCase.locate(any(), any()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES")));

        SyncSalesNoteUseCase useCase = new SyncSalesNoteUseCase(
                new WingestSalesNoteGateway(headerRepository, lineRepository, counterService),
                new SalesNoteDtoMapper(),
                locateCustomerUseCase,
                new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase),
                locateProductUseCase,
                new SalesNotePostalCodeResolver(locatePostalCodeUseCase));

        controller = new SalesNoteSyncController(useCase);
    }

    @Test
    @DisplayName("The reload after the save that finds no row answers 503 technical_error with the canonical message")
    void reloadAfterSaveFindsNoRow_returns503TechnicalError() {
        ResponseEntity<?> response = syncThroughHttpEdge(aNoteDto());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isInstanceOf(ErrorResponse.class);
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(body.error()).isEqualTo("technical_error");
        assertThat(body.message())
                .contains("persistence_failure")
                .contains("missing after save");
    }

    // The sync controller does not map the failures itself (ADR-058): the single HTTP edge of the
    // bridge is the global advice, so the exception that leaves the controller is rendered there.
    private ResponseEntity<?> syncThroughHttpEdge(SalesNoteDto dto) {
        try {
            return controller.sync(dto);
        } catch (TechnicalFailureException ex) {
            return httpEdge.handleTechnicalFailure(ex, request);
        }
    }

    // --- DTO fixtures ------------------------------------------------------

    // The payload Datom sends: one line, and the totals that line explains.
    private static SalesNoteDto aNoteDto() {
        return new SalesNoteDto(
                2026,
                "MAIN",
                NOTE_NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(CUSTOMER_CODE, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000")),
                List.of(aLineDto()));
    }

    private static SalesNoteLineDto aLineDto() {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                SKU,
                "Description 1",
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1"),
                new SalesNoteWarrantyDto("NONE", 0),
                new SalesNoteLinePricingDto(new BigDecimal("60.00"), new BigDecimal("100.00"), null),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
    }

    private static SalesNoteTotalsDto totalsWithOneLine() {
        return new SalesNoteTotalsDto(new BigDecimal("100.00"), new BigDecimal("21.00"),
                new BigDecimal("0.00"), new BigDecimal("121.00"),
                List.of(new SalesNoteVatBreakdownLineDto("STANDARD", new BigDecimal("21.00"),
                        new BigDecimal("100.00"), new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }
}
