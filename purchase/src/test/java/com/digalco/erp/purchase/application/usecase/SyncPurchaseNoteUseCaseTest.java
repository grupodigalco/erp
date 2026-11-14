package com.digalco.erp.purchase.application.usecase;

import static com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures.PAYMENT_METHOD_NAME;
import static com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures.aCommand;
import static com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures.aLine;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

@DisplayName("SyncPurchaseNoteUseCase (RF-8 purchase note synchronization)")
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
                productReference,
                new PurchaseNoteDtoMapper());
    }

    @Test
    @DisplayName("a valid note is persisted and the DTO of the persisted note is returned")
    void a_valid_note_is_persisted_and_the_dto_of_the_persisted_note_is_returned() {
        givenEveryGuardPasses();
        givenTheGatewayPersistsTheNote();

        PurchaseNoteDto dto = useCase.execute(aCommand());

        assertThat(dto.exercise()).isEqualTo(2026);
        assertThat(dto.series()).isEqualTo("MAIN");
        assertThat(dto.number()).isEqualTo(42);
        assertThat(dto.totals().total()).isEqualByComparingTo("36.30");
        assertThat(dto.lines()).hasSize(1);
        assertThat(dto.lines().get(0).sku()).isEqualTo("ART-1");
    }

    @Test
    @DisplayName("the DTO is built from the note the gateway persisted, not from the payload")
    void the_dto_is_built_from_the_note_the_gateway_persisted_not_from_the_payload() {
        givenEveryGuardPasses();
        givenTheGatewayPersistsTheNote();

        PurchaseNoteDto dto = useCase.execute(aCommand());

        assertThat(dto.provider().code()).isEqualTo(42);
        assertThat(dto.paymentMethod().paymentMethod()).isEqualTo(PAYMENT_METHOD_NAME);
        assertThat(dto.currency().currency()).isEqualTo("EUR");
        assertThat(dto.taxConfiguration().vatRegime()).isEqualTo("R1");
    }

    @Test
    @DisplayName("the aggregate persisted is the one built from the command")
    void the_aggregate_persisted_is_the_one_built_from_the_command() {
        givenEveryGuardPasses();

        useCase.execute(aCommand());

        ArgumentCaptor<PurchaseNote> persisted = ArgumentCaptor.forClass(PurchaseNote.class);
        ArgumentCaptor<PaymentMethodProjection> projection = ArgumentCaptor.forClass(PaymentMethodProjection.class);
        verify(purchaseNoteRepository).save(persisted.capture(), projection.capture());
        PurchaseNote note = persisted.getValue();
        assertThat(projection.getValue())
                .as("the resolved catalogue projection travels to the persistence layer")
                .isEqualTo(new PaymentMethodProjection("C1", "Contado", false));
        assertThat(note.id()).isEqualTo(PurchaseNoteId.create(2026, 42));
        assertThat(note.provider().code()).isEqualTo(Code.create(42));
        assertThat(note.totals().total().value()).isEqualByComparingTo("36.30");
        assertThat(note.lines()).hasSize(1);
        assertThat(note.lines().get(0).sku().value()).isEqualTo("ART-1");
    }

    @Test
    @DisplayName("an already invoiced note is rejected as a conflict and is not persisted")
    void an_already_invoiced_note_is_rejected_as_a_conflict_and_is_not_persisted() {
        givenEveryGuardPasses();
        when(purchaseNoteRepository.isAlreadyInvoiced(PurchaseNoteId.create(2026, 42))).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(aCommand()))
                .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class)
                .hasMessageContaining("already invoiced");

        verify(purchaseNoteRepository, never()).save(any(), any());
        verify(providerReference, never()).existsProvider(any());
    }

    @Test
    @DisplayName("an unknown provider is rejected as a missing reference and is not persisted")
    void an_unknown_provider_is_rejected_as_a_missing_reference_and_is_not_persisted() {
        givenEveryGuardPasses();
        when(providerReference.existsProvider(Code.create(42))).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(aCommand()))
                .isInstanceOf(PurchaseNoteProviderNotFoundException.class)
                .extracting(failure -> ((PurchaseNoteProviderNotFoundException) failure).errorCode())
                .isEqualTo("provider_not_found");

        verify(purchaseNoteRepository, never()).save(any(), any());
        verify(paymentMethodReference, never()).resolve(any());
    }

    @Test
    @DisplayName("an unknown payment method is rejected as a missing reference and is not persisted")
    void an_unknown_payment_method_is_rejected_as_a_missing_reference_and_is_not_persisted() {
        givenEveryGuardPasses();
        when(paymentMethodReference.resolve(any()))
                .thenThrow(new PurchaseNotePaymentMethodNotFoundException("C1"));

        assertThatThrownBy(() -> useCase.execute(aCommand()))
                .isInstanceOf(PurchaseNotePaymentMethodNotFoundException.class)
                .extracting(failure -> ((PurchaseNotePaymentMethodNotFoundException) failure).errorCode())
                .isEqualTo("payment_method_not_found");

        verify(purchaseNoteRepository, never()).save(any(), any());
        verify(productReference, never()).existsProduct(any());
    }

    @Test
    @DisplayName("an unknown article of a line is rejected as a missing reference and is not persisted")
    void an_unknown_article_of_a_line_is_rejected_as_a_missing_reference_and_is_not_persisted() {
        givenEveryGuardPasses();
        when(productReference.existsProduct(ProductSku.create("ART-1"))).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(aCommand()))
                .isInstanceOf(PurchaseNoteProductNotFoundException.class)
                .extracting(failure -> ((PurchaseNoteProductNotFoundException) failure).errorCode())
                .isEqualTo("product_not_found");

        verify(purchaseNoteRepository, never()).save(any(), any());
    }

    @Test
    @DisplayName("a note whose breakdown does not match its lines is rejected and is not persisted")
    void a_note_whose_breakdown_does_not_match_its_lines_is_rejected_and_is_not_persisted() {
        givenEveryGuardPasses();

        assertThatThrownBy(() -> useCase.execute(aCommandWithTaxableBase(new BigDecimal("99.00"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("does not match the sum of the line totals");

        verify(purchaseNoteRepository, never()).save(any(), any());
    }

    @Test
    @DisplayName("an invalid exercise is rejected as a malformed payload and is not persisted")
    void an_invalid_exercise_is_rejected_as_a_malformed_payload_and_is_not_persisted() {
        givenEveryGuardPasses();

        assertThatThrownBy(() -> useCase.execute(aCommandWithExercise(202)))
                .isInstanceOf(InvalidExerciseException.class);

        verify(purchaseNoteRepository, never()).save(any(), any());
    }

    private void givenEveryGuardPasses() {
        when(purchaseNoteRepository.isAlreadyInvoiced(any())).thenReturn(false);
        when(providerReference.existsProvider(any())).thenReturn(true);
        when(productReference.existsProduct(any())).thenReturn(true);
        when(paymentMethodReference.resolve(any()))
                .thenReturn(new PaymentMethodProjection("C1", "Contado", false));
    }

    // The gateway answers with the note that is really persisted in the external ERP: the use
    // case translates that note, never the payload it received.
    private void givenTheGatewayPersistsTheNote() {
        when(purchaseNoteRepository.save(any(), any()))
                .thenReturn(PurchaseNoteCommandMapper.toDomain(aCommand(),
                        PurchaseNoteCommandMapper.Construction.VALIDATED));
    }

    private static PurchaseNoteCommand aCommandWithTaxableBase(BigDecimal taxableBase) {
        return new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(),
                new PurchaseNoteCommand.Totals(taxableBase, new BigDecimal("6.30"), new BigDecimal("0.00"),
                        new BigDecimal("105.30"),
                        List.of(new PurchaseNoteCommand.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                taxableBase, new BigDecimal("6.30"), new BigDecimal("105.30")))),
                null, aCommand().observations(), aCommand().currency(), List.of(aLine()));
    }

    private static PurchaseNoteCommand aCommandWithExercise(int exercise) {
        return new PurchaseNoteCommand(
                exercise, aCommand().series(), aCommand().number(), aCommand().dates(), aCommand().references(),
                aCommand().provider(), null, aCommand().paymentMethod(), null, aCommand().taxConfiguration(),
                aCommand().totals(), null, aCommand().observations(), aCommand().currency(), List.of(aLine()));
    }
}
