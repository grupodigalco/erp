package com.digalco.erp.purchase.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("DeletePurchaseNoteUseCase (RF-8c purchase note deletion)")
class DeletePurchaseNoteUseCaseTest {

    private static final Exercise EXERCISE = Exercise.create(2026);

    private static final NoteNumber NUMBER = NoteNumber.create(42);

    private static final PurchaseNoteId ID = PurchaseNoteId.create(EXERCISE, NUMBER);

    private static final DeletePurchaseNoteCommand COMMAND = new DeletePurchaseNoteCommand(EXERCISE, NUMBER);

    private final ErpPurchaseNoteGateway gateway = mock(ErpPurchaseNoteGateway.class);

    private final DeletePurchaseNoteUseCase useCase = new DeletePurchaseNoteUseCase(gateway);

    @Nested
    @DisplayName("ExistingNotInvoiced")
    class ExistingNotInvoiced {

        @Test
        @DisplayName("deletes the note that exists and is not invoiced")
        void execute_deletes_a_note_that_exists_and_is_not_invoiced() {
            when(gateway.exists(ID)).thenReturn(true);
            when(gateway.isAlreadyInvoiced(ID)).thenReturn(false);

            useCase.execute(COMMAND);

            verify(gateway).delete(ID);
        }

        @Test
        @DisplayName("hands the identity built from the exercise and the number to the gateway")
        void execute_hands_the_identity_of_the_command_to_the_gateway() {
            when(gateway.exists(ID)).thenReturn(true);
            when(gateway.isAlreadyInvoiced(ID)).thenReturn(false);

            useCase.execute(COMMAND);

            ArgumentCaptor<PurchaseNoteId> captor = ArgumentCaptor.forClass(PurchaseNoteId.class);
            verify(gateway).delete(captor.capture());
            assertThat(captor.getValue()).isEqualTo(PurchaseNoteId.create(Exercise.create(2026),
                    NoteNumber.create(42)));
        }
    }

    @Nested
    @DisplayName("NotFound")
    class NotFound {

        @Test
        @DisplayName("rejects a note that does not exist")
        void execute_rejects_a_note_that_does_not_exist() {
            when(gateway.exists(ID)).thenReturn(false);

            assertThatThrownBy(() -> useCase.execute(COMMAND))
                    .isInstanceOf(PurchaseNoteNotFoundException.class)
                    .hasMessageContaining("does not exist in the external ERP");
        }

        @Test
        @DisplayName("never deletes the note when it does not exist")
        void execute_never_deletes_when_the_note_does_not_exist() {
            when(gateway.exists(ID)).thenReturn(false);

            assertThatThrownBy(() -> useCase.execute(COMMAND))
                    .isInstanceOf(PurchaseNoteNotFoundException.class);

            verify(gateway, never()).delete(ID);
        }

        @Test
        @DisplayName("never consults the billing state when the note does not exist")
        void execute_never_consults_the_billing_state_when_the_note_does_not_exist() {
            when(gateway.exists(ID)).thenReturn(false);

            assertThatThrownBy(() -> useCase.execute(COMMAND))
                    .isInstanceOf(PurchaseNoteNotFoundException.class);

            verify(gateway, never()).isAlreadyInvoiced(ID);
        }
    }

    @Nested
    @DisplayName("AlreadyInvoiced")
    class AlreadyInvoiced {

        @Test
        @DisplayName("rejects a note that is already invoiced")
        void execute_rejects_a_note_that_is_already_invoiced() {
            when(gateway.exists(ID)).thenReturn(true);
            when(gateway.isAlreadyInvoiced(ID)).thenReturn(true);

            assertThatThrownBy(() -> useCase.execute(COMMAND))
                    .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class)
                    .hasMessageContaining("already invoiced");
        }

        @Test
        @DisplayName("never deletes the note when it is invoiced")
        void execute_never_deletes_when_the_note_is_invoiced() {
            when(gateway.exists(ID)).thenReturn(true);
            when(gateway.isAlreadyInvoiced(ID)).thenReturn(true);

            assertThatThrownBy(() -> useCase.execute(COMMAND))
                    .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class);

            verify(gateway, never()).delete(ID);
        }
    }
}
