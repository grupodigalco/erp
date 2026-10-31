package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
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
