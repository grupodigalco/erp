package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("SyncSalesNoteUseCase (RF-7 sales note synchronization)")
class SyncSalesNoteUseCaseTest {

    private final ErpSalesNoteGateway gateway = mock(ErpSalesNoteGateway.class);

    private final SalesNoteDtoMapper mapper = new SalesNoteDtoMapper();

    private final SyncSalesNoteUseCase useCase = new SyncSalesNoteUseCase(gateway, mapper);

    @Nested
    @DisplayName("AlreadyInvoiced")
    class AlreadyInvoiced {

        @Test
        @DisplayName("aborts with SalesNoteAlreadyInvoicedException when the note is invoiced in the external ERP")
        void execute_rejects_a_note_that_is_already_invoiced() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class)
                    .hasMessageContaining("2026/1/42");
        }

        @Test
        @DisplayName("never writes to the external ERP when the note is invoiced")
        void execute_never_writes_when_the_note_is_invoiced() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            verify(gateway, never()).update(any());
            verify(gateway, never()).create(any());
        }
    }

    @Nested
    @DisplayName("ExistingNotInvoiced")
    class ExistingNotInvoiced {

        @Test
        @DisplayName("updates the note and reports the UPDATED action")
        void execute_updates_an_existing_note() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));

            SalesNoteSyncResult result = useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<SalesNote> captor = ArgumentCaptor.forClass(SalesNote.class);
            verify(gateway).update(captor.capture());
            verify(gateway, never()).create(any());
            assertThat(captor.getValue().exercise().value()).isEqualTo(2026);
            assertThat(captor.getValue().series().code()).isEqualTo(1);
            assertThat(captor.getValue().number().value()).isEqualTo(42);
            assertThat(result.action()).isEqualTo(SalesNoteSyncResult.Action.UPDATED);
            assertThat(result.exercise()).isEqualTo(2026);
            assertThat(result.series()).isEqualTo(1);
            assertThat(result.number()).isEqualTo(42);
            assertThat(result.timestamp()).isNotNull();
        }

        @Test
        @DisplayName("looks the note up by its full natural key")
        void execute_looks_the_note_up_by_its_natural_key() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));

            useCase.execute(minimalValidNoteDto());

            verify(gateway).findNoteStatus(Exercise.create(2026), BillingSeries.MAIN, NoteNumber.create(42));
        }
    }

    @Nested
    @DisplayName("NotFound")
    class NotFound {

        @Test
        @DisplayName("creates the note and reports the CREATED action")
        void execute_creates_a_note_that_does_not_exist() {
            when(gateway.findNoteStatus(any(), any(), any())).thenReturn(Optional.empty());

            SalesNoteSyncResult result = useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<SalesNote> captor = ArgumentCaptor.forClass(SalesNote.class);
            verify(gateway).create(captor.capture());
            verify(gateway, never()).update(any());
            assertThat(captor.getValue().exercise().value()).isEqualTo(2026);
            assertThat(captor.getValue().series().code()).isEqualTo(1);
            assertThat(captor.getValue().number().value()).isEqualTo(42);
            assertThat(result.action()).isEqualTo(SalesNoteSyncResult.Action.CREATED);
            assertThat(result.exercise()).isEqualTo(2026);
            assertThat(result.series()).isEqualTo(1);
            assertThat(result.number()).isEqualTo(42);
            assertThat(result.timestamp()).isNotNull();
        }
    }

    @Nested
    @DisplayName("InvalidPayload")
    class InvalidPayload {

        @Test
        @DisplayName("propagates the domain error and never touches the external ERP")
        void execute_propagates_the_domain_error_of_an_invalid_note() {
            assertThatThrownBy(() -> useCase.execute(noteDtoWithoutCurrency()))
                    .isInstanceOf(InvalidSalesNoteException.class)
                    .hasMessageContaining("currency");

            verifyNoInteractions(gateway);
        }
    }

    private static SalesNoteDto minimalValidNoteDto() {
        return noteDtoWithCurrency(currency());
    }

    private static SalesNoteDto noteDtoWithoutCurrency() {
        return noteDtoWithCurrency(null);
    }

    private static SalesNoteDto noteDtoWithCurrency(SalesNoteCurrencyDto currency) {
        return new SalesNoteDto(
                2026,
                1,
                42,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(1001, "Cliente Uno S.L."),
                null,
                null,
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                new SalesNoteTotalsDto(new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), new BigDecimal("0.00"), List.of()),
                null,
                new SalesNoteObservationsDto(null, null),
                currency,
                List.of());
    }

    private static SalesNoteCurrencyDto currency() {
        return new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000"));
    }
}
