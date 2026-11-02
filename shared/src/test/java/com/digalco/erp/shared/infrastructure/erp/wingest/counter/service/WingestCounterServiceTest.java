package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("WingestCounterService (Wingest-internal technical sequences)")
class WingestCounterServiceTest {

    private final WingestNewContadorJpaRepository repository = mock(WingestNewContadorJpaRepository.class);

    private final WingestCounterService service = new WingestCounterService(repository);

    @Test
    @DisplayName("nextValue() creates the missing row with number 0 before incrementing it")
    void nextValueCreatesTheMissingRowWithNumberZeroBeforeIncrementingIt() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.increment(id, "datom")).thenReturn(1);
        when(repository.findNumeroById(id)).thenReturn(Optional.of(1L));

        long allocated = service.nextValue(id, "datom");

        assertThat(allocated).isEqualTo(1L);
        ArgumentCaptor<NewContadorEntity> created = ArgumentCaptor.forClass(NewContadorEntity.class);
        verify(repository).save(created.capture());
        assertThat(created.getValue().getNumero()).isZero();
        assertThat(created.getValue().getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("nextValue() fails loudly when the increment affects no row")
    void nextValueFailsLoudlyWhenTheIncrementAffectsNoRow() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();
        when(repository.findById(id)).thenReturn(Optional.of(new NewContadorEntity(id, 0L, "datom")));
        when(repository.increment(id, "datom")).thenReturn(0);

        assertThatThrownBy(() -> service.nextValue(id, "datom"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("IDVENTA");
    }

    @Test
    @DisplayName("nextValue() fails loudly when the stored number cannot be read back")
    void nextValueFailsLoudlyWhenTheStoredNumberCannotBeReadBack() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();
        when(repository.findById(id)).thenReturn(Optional.of(new NewContadorEntity(id, 0L, "datom")));
        when(repository.increment(id, "datom")).thenReturn(1);
        when(repository.findNumeroById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.nextValue(id, "datom"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("IDVENTA");
    }

    @Test
    @DisplayName("nextLineIds() reserves a consecutive block and advances the counter by the number of lines")
    void nextLineIdsReservesAConsecutiveBlockAndAdvancesTheCounter() {
        NewContadorEntityId id = NewContadorEntityId.forLineId();
        when(repository.findById(id)).thenReturn(Optional.of(new NewContadorEntity(id, 9L, "datom")));
        when(repository.incrementBy(id, 3, "datom")).thenReturn(1);
        when(repository.findNumeroById(id)).thenReturn(Optional.of(12L));

        List<Long> reserved = service.nextLineIds("datom", 3);

        assertThat(reserved).containsExactly(10L, 11L, 12L);
        verify(repository).incrementBy(id, 3, "datom");
    }

    @Test
    @DisplayName("nextLineIds() creates the missing 'IDLINEA' key before reserving the block")
    void nextLineIdsCreatesTheMissingKeyBeforeReservingTheBlock() {
        NewContadorEntityId id = NewContadorEntityId.forLineId();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.incrementBy(id, 2, "datom")).thenReturn(1);
        when(repository.findNumeroById(id)).thenReturn(Optional.of(2L));

        List<Long> reserved = service.nextLineIds("datom", 2);

        assertThat(reserved).containsExactly(1L, 2L);
        ArgumentCaptor<NewContadorEntity> created = ArgumentCaptor.forClass(NewContadorEntity.class);
        verify(repository).save(created.capture());
        assertThat(created.getValue().getNumero()).isZero();
        assertThat(created.getValue().getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("nextLineIds() without lines reserves nothing and does not touch the counter")
    void nextLineIdsWithoutLinesReservesNothing() {
        assertThat(service.nextLineIds("datom", 0)).isEmpty();
        assertThat(service.nextLineIds("datom", -1)).isEmpty();

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("nextLineIds() fails loudly when the increment affects no row")
    void nextLineIdsFailsLoudlyWhenTheIncrementAffectsNoRow() {
        NewContadorEntityId id = NewContadorEntityId.forLineId();
        when(repository.findById(id)).thenReturn(Optional.of(new NewContadorEntity(id, 9L, "datom")));
        when(repository.incrementBy(id, 3, "datom")).thenReturn(0);

        assertThatThrownBy(() -> service.nextLineIds("datom", 3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("IDLINEA");
    }

    @Test
    @DisplayName("nextSalesId() allocates on the 'IDVENTA' key")
    void nextSalesIdAllocatesOnTheSalesIdKey() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();
        when(repository.findById(id)).thenReturn(Optional.of(new NewContadorEntity(id, 0L, "datom")));
        when(repository.increment(id, "datom")).thenReturn(1);
        when(repository.findNumeroById(id)).thenReturn(Optional.of(9L));

        assertThat(service.nextSalesId("datom")).isEqualTo(9L);
        verify(repository).increment(id, "datom");
    }
}
