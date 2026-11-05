package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("DeleteSalesNoteUseCase (RF-7c sales note deletion)")
class DeleteSalesNoteUseCaseTest {

    private static final int EXERCISE = 2026;

    private static final int NUMBER = 42;

    private static final Exercise EXERCISE_KEY = Exercise.create(EXERCISE);

    private static final NoteNumber NUMBER_KEY = NoteNumber.create(NUMBER);

    private final ErpSalesNoteGateway gateway = mock(ErpSalesNoteGateway.class);

    private final DeleteSalesNoteUseCase useCase = new DeleteSalesNoteUseCase(gateway);

    @Nested
    @DisplayName("ExistingNotInvoiced")
    class ExistingNotInvoiced {

        @Test
        @DisplayName("deletes the note that exists and is not invoiced")
        void execute_deletes_a_note_that_exists_and_is_not_invoiced() {
            when(gateway.findNoteStatus(any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));

            useCase.execute(EXERCISE_KEY, NUMBER_KEY);

            verify(gateway).delete(EXERCISE_KEY, NUMBER_KEY);
        }
    }

    @Nested
    @DisplayName("AlreadyInvoiced")
    class AlreadyInvoiced {

        @Test
        @DisplayName("aborts with SalesNoteAlreadyInvoicedException when the note is invoiced")
        void execute_rejects_a_note_that_is_already_invoiced() {
            when(gateway.findNoteStatus(any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));

            assertThatThrownBy(() -> useCase.execute(EXERCISE_KEY, NUMBER_KEY))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class)
                    .hasMessageContaining("2026/42");
        }

        @Test
        @DisplayName("never deletes the note when it is invoiced")
        void execute_never_deletes_when_the_note_is_invoiced() {
            when(gateway.findNoteStatus(any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));

            assertThatThrownBy(() -> useCase.execute(EXERCISE_KEY, NUMBER_KEY))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            verify(gateway, never()).delete(any(), any());
        }
    }

    @Nested
    @DisplayName("NotFound")
    class NotFound {

        @Test
        @DisplayName("aborts with SalesNoteNotFoundException when the note does not exist")
        void execute_rejects_a_note_that_does_not_exist() {
            when(gateway.findNoteStatus(any(), any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(EXERCISE_KEY, NUMBER_KEY))
                    .isInstanceOf(SalesNoteNotFoundException.class)
                    .hasMessageContaining("2026/42");
        }

        @Test
        @DisplayName("never deletes anything when the note does not exist")
        void execute_never_deletes_when_the_note_does_not_exist() {
            when(gateway.findNoteStatus(any(), any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(EXERCISE_KEY, NUMBER_KEY))
                    .isInstanceOf(SalesNoteNotFoundException.class);

            verify(gateway, never()).delete(any(), any());
        }
    }
}
