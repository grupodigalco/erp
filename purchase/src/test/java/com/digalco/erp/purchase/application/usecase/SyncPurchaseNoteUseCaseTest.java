package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteSyncError;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncPurchaseNoteUseCaseTest {

    private ErpPurchaseNoteGateway purchaseNoteRepository;
    private ErpPurchaseProviderReferenceGateway providerReference;
    private ErpPurchasePaymentMethodReferenceGateway paymentMethodReference;
    private ErpPurchaseProductReferenceGateway productReference;
    private SyncPurchaseNoteUseCase useCase;

    @BeforeEach
    void setUp() {
        purchaseNoteRepository = mock(ErpPurchaseNoteGateway.class);
        providerReference = mock(ErpPurchaseProviderReferenceGateway.class);
        paymentMethodReference = mock(ErpPurchasePaymentMethodReferenceGateway.class);
        productReference = mock(ErpPurchaseProductReferenceGateway.class);
        useCase = new SyncPurchaseNoteUseCase(
                purchaseNoteRepository,
                providerReference,
                paymentMethodReference,
                productReference);
    }

    @Test
    void sync_with_a_valid_note_persists_it_and_returns_the_note_id() {
        givenEveryGuardPasses();

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(validCommand());

        assertThat(result).isInstanceOf(Result.Ok.class);
        assertThat(okValue(result)).isEqualTo(PurchaseNoteId.create(26, 7));
    }

    @Test
    void sync_with_a_valid_note_persists_the_aggregate_built_from_the_command() {
        givenEveryGuardPasses();

        useCase.execute(validCommand());

        ArgumentCaptor<PurchaseNote> persisted = ArgumentCaptor.forClass(PurchaseNote.class);
        verify(purchaseNoteRepository).save(persisted.capture());
        PurchaseNote note = persisted.getValue();
        assertThat(note.id()).isEqualTo(PurchaseNoteId.create(26, 7));
        assertThat(note.issueDate()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(note.providerCode()).isEqualTo(Code.create(42));
        assertThat(note.paymentMethodCode()).isEqualTo(PaymentMethodCode.create("C1"));
        assertThat(note.taxableBase()).isEqualTo(MonetaryAmount.create(new BigDecimal("30.00")));
        assertThat(note.vatAmount()).isEqualTo(MonetaryAmount.create(new BigDecimal("6.30")));
        assertThat(note.totalAmount()).isEqualTo(MonetaryAmount.create(new BigDecimal("36.30")));
        assertThat(note.lines()).hasSize(2);
        assertThat(note.lines().get(0).productCode()).isEqualTo("ART-1");
        assertThat(note.lines().get(1).productCode()).isEqualTo("ART-2");
    }

    @Test
    void sync_with_an_already_invoiced_note_fails_with_a_conflict_and_does_not_persist_it() {
        givenEveryGuardPasses();
        when(purchaseNoteRepository.isAlreadyInvoiced(PurchaseNoteId.create(26, 7))).thenReturn(true);

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(validCommand());

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isEqualTo(new PurchaseNoteSyncError.AlreadyInvoiced(PurchaseNoteId.create(26, 7)));
        verify(purchaseNoteRepository, never()).save(any());
        verify(providerReference, never()).existsProvider(any());
    }

    @Test
    void sync_with_an_unknown_provider_fails_with_provider_not_found_and_does_not_persist_it() {
        givenEveryGuardPasses();
        when(providerReference.existsProvider(Code.create(42))).thenReturn(false);

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(validCommand());

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isEqualTo(new PurchaseNoteSyncError.ProviderNotFound(Code.create(42)));
        verify(purchaseNoteRepository, never()).save(any());
        verify(paymentMethodReference, never()).existsPaymentMethod(any());
    }

    @Test
    void sync_with_an_unknown_payment_method_fails_with_payment_method_not_found_and_does_not_persist_it() {
        givenEveryGuardPasses();
        when(paymentMethodReference.existsPaymentMethod(PaymentMethodCode.create("C1"))).thenReturn(false);

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(validCommand());

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result))
                .isEqualTo(new PurchaseNoteSyncError.PaymentMethodNotFound(PaymentMethodCode.create("C1")));
        verify(purchaseNoteRepository, never()).save(any());
        verify(productReference, never()).existsProduct(any());
    }

    @Test
    void sync_with_an_unknown_article_in_a_line_fails_with_product_not_found_and_does_not_persist_it() {
        givenEveryGuardPasses();
        when(productReference.existsProduct("ART-2")).thenReturn(false);

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(validCommand());

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isEqualTo(new PurchaseNoteSyncError.ProductNotFound("ART-2"));
        verify(purchaseNoteRepository, never()).save(any());
    }

    @Test
    void sync_with_lines_that_do_not_match_the_header_fails_with_a_domain_validation_error() {
        givenEveryGuardPasses();

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(commandWithTaxableBase(new BigDecimal("99.00")));

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isInstanceOf(PurchaseNoteSyncError.DomainValidationError.class);
        assertThat(((PurchaseNoteSyncError.DomainValidationError) errorCause(result)).message())
                .contains("99.00")
                .contains("30.00");
        verify(purchaseNoteRepository, never()).save(any());
    }

    @Test
    void sync_with_an_invalid_exercise_fails_with_a_malformed_payload() {
        givenEveryGuardPasses();

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(commandWithExercise(202));

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isInstanceOf(PurchaseNoteSyncError.MalformedPayload.class);
        verify(purchaseNoteRepository, never()).save(any());
    }

    @Test
    void sync_with_a_non_positive_provider_code_fails_with_a_malformed_payload_and_does_not_persist_it() {
        givenEveryGuardPasses();

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(commandWithProviderCode(0));

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isInstanceOf(PurchaseNoteSyncError.MalformedPayload.class);
        verify(purchaseNoteRepository, never()).save(any());
    }

    @Test
    void sync_with_a_non_positive_note_number_fails_with_a_malformed_payload_and_does_not_persist_it() {
        givenEveryGuardPasses();

        Result<PurchaseNoteId, PurchaseNoteSyncError> result = useCase.execute(commandWithNoteNumber(0));

        assertThat(result).isInstanceOf(Result.Error.class);
        assertThat(errorCause(result)).isInstanceOf(PurchaseNoteSyncError.MalformedPayload.class);
        assertThat(((PurchaseNoteSyncError.MalformedPayload) errorCause(result)).message())
                .isEqualTo("purchase note number must be greater than 0");
        verify(purchaseNoteRepository, never()).save(any());
    }

    private void givenEveryGuardPasses() {
        when(purchaseNoteRepository.isAlreadyInvoiced(any())).thenReturn(false);
        when(providerReference.existsProvider(any())).thenReturn(true);
        when(paymentMethodReference.existsPaymentMethod(any())).thenReturn(true);
        when(productReference.existsProduct(any())).thenReturn(true);
    }

    @SuppressWarnings("unchecked")
    private PurchaseNoteId okValue(Result<PurchaseNoteId, PurchaseNoteSyncError> result) {
        return ((Result.Ok<PurchaseNoteId, PurchaseNoteSyncError>) result).value();
    }

    private PurchaseNoteSyncError errorCause(Result<PurchaseNoteId, PurchaseNoteSyncError> result) {
        return ((Result.Error<PurchaseNoteId, PurchaseNoteSyncError>) result).cause();
    }

    private PurchaseNoteCommand validCommand() {
        return new PurchaseNoteCommand(
                26,
                7,
                LocalDate.of(2026, 3, 1),
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(
                        new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                                new BigDecimal("15.00"), new BigDecimal("10.00"), "raw material"),
                        new PurchaseNoteLineCommand(2, "ART-2", new BigDecimal("1.000000"),
                                new BigDecimal("20.00"), new BigDecimal("20.00"), null)));
    }

    private PurchaseNoteCommand commandWithTaxableBase(BigDecimal taxableBase) {
        return new PurchaseNoteCommand(
                26,
                7,
                LocalDate.of(2026, 3, 1),
                42,
                "C1",
                taxableBase,
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                validCommand().lines());
    }

    private PurchaseNoteCommand commandWithProviderCode(int providerCode) {
        return new PurchaseNoteCommand(
                26,
                7,
                LocalDate.of(2026, 3, 1),
                providerCode,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                validCommand().lines());
    }

    private PurchaseNoteCommand commandWithNoteNumber(int noteNumber) {
        return new PurchaseNoteCommand(
                26,
                noteNumber,
                LocalDate.of(2026, 3, 1),
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                validCommand().lines());
    }

    private PurchaseNoteCommand commandWithExercise(int exercise) {
        return new PurchaseNoteCommand(
                exercise,
                7,
                LocalDate.of(2026, 3, 1),
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                validCommand().lines());
    }
}
