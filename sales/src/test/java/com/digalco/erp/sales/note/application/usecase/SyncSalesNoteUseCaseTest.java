package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("SyncSalesNoteUseCase (RF-7 sales note synchronization)")
class SyncSalesNoteUseCaseTest {

    private static final int CUSTOMER_CODE = 1001;

    private final ErpSalesNoteGateway gateway = mock(ErpSalesNoteGateway.class);

    private final SalesNoteDtoMapper mapper = new SalesNoteDtoMapper();

    private final LocateCustomerUseCase locateCustomerUseCase = mock(LocateCustomerUseCase.class);

    private final SyncSalesNoteUseCase useCase =
            new SyncSalesNoteUseCase(gateway, mapper, locateCustomerUseCase);

    @Nested
    @DisplayName("AlreadyInvoiced")
    class AlreadyInvoiced {

        @Test
        @DisplayName("aborts with SalesNoteAlreadyInvoicedException when the note is invoiced in the external ERP")
        void execute_rejects_a_note_that_is_already_invoiced() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class)
                    .hasMessageContaining("2026/1/42");
        }

        @Test
        @DisplayName("never writes to the external ERP when the note is invoiced")
        void execute_never_writes_when_the_note_is_invoiced() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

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
            givenAnExistingCustomer();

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
            givenAnExistingCustomer();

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
            givenAnExistingCustomer();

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
    @DisplayName("CustomerExistence")
    class CustomerExistence {

        @Test
        @DisplayName("creates the note when the customer exists in the external ERP")
        void execute_creates_the_note_when_the_customer_exists() {
            when(gateway.findNoteStatus(any(), any(), any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            verify(gateway).create(any());
        }

        @Test
        @DisplayName("aborts with SalesNoteCustomerNotFoundException when the customer does not exist")
        void execute_rejects_a_note_whose_customer_does_not_exist() {
            when(gateway.findNoteStatus(any(), any(), any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class)
                    .hasMessageContaining(String.valueOf(CUSTOMER_CODE));
        }

        @Test
        @DisplayName("never writes to the external ERP when the customer does not exist")
        void execute_never_writes_when_the_customer_does_not_exist() {
            when(gateway.findNoteStatus(any(), any(), any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class);

            verify(gateway, never()).create(any());
            verify(gateway, never()).update(any());
        }

        @Test
        @DisplayName("the already invoiced guard wins over the customer existence check")
        void execute_reports_the_already_invoiced_note_before_the_customer_check() {
            when(gateway.findNoteStatus(any(), any(), any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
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

    private void givenAnExistingCustomer() {
        when(locateCustomerUseCase.locate(any()))
                .thenReturn(Optional.of(new CustomerReferenceProjection(CUSTOMER_CODE, "Cliente Uno S.L.")));
    }

    private static SalesNoteDto minimalValidNoteDto() {
        return SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE);
    }

    private static SalesNoteDto noteDtoWithoutCurrency() {
        return SalesNoteDtoMother.aNoteDtoWithoutCurrency(CUSTOMER_CODE);
    }
}
