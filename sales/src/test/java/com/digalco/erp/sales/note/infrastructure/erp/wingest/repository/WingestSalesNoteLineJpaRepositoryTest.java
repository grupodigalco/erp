package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class WingestSalesNoteLineJpaRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestSalesNoteLineJpaRepository repository;

    @Test
    @DisplayName("The lines of a note are listed ordered by line number")
    void listsTheLinesOfANoteOrderedByLineNumber() {
        persistNote(2026, 42);
        persistLine(2026, 42, 3);
        persistLine(2026, 42, 1);
        persistLine(2026, 42, 2);
        entityManager.clear();

        List<SalesNoteLineEntity> lines =
                repository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 2026, 42);

        assertThat(lines).hasSize(3);
        assertThat(lines).extracting(line -> line.getIdentification().getNumlin())
                .containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("The lines of another note are not listed")
    void doesNotListTheLinesOfAnotherNote() {
        persistNote(2026, 42);
        persistLine(2026, 42, 1);
        persistNote(2026, 43);
        persistLine(2026, 43, 1);
        entityManager.clear();

        List<SalesNoteLineEntity> lines =
                repository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 2026, 42);

        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getIdentification().getNumalb()).isEqualTo(42);
    }

    @Test
    @DisplayName("A note without lines lists no lines")
    void listsNoLinesForANoteWithoutLines() {
        persistNote(2026, 42);

        List<SalesNoteLineEntity> lines =
                repository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 2026, 42);

        assertThat(lines).isEmpty();
    }

    private SalesNoteEntity persistNote(int ejealb, int numalb) {
        SalesNoteEntity note = new SalesNoteEntity();
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan("B");
        id.setEjealb(ejealb);
        id.setNumalb(numalb);
        note.setId(id);
        entityManager.persist(note);
        return note;
    }

    private SalesNoteLineEntity persistLine(int ejealb, int numalb, int numlin) {
        SalesNoteLineEntity line = new SalesNoteLineEntity();
        line.getIdentification().setCan("B");
        line.getIdentification().setEjealb(ejealb);
        line.getIdentification().setNumalb(numalb);
        line.getIdentification().setNumlin(numlin);
        entityManager.persist(line);
        return line;
    }
}
