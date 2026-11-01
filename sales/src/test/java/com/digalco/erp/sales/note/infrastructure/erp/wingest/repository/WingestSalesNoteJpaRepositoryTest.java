package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class WingestSalesNoteJpaRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestSalesNoteJpaRepository repository;

    @Test
    @DisplayName("The JPA slice boots with the sales note entity and its repository")
    void contextBoots() {
        assertThat(entityManager).isNotNull();
        assertThat(repository).isNotNull();
    }

    @Test
    @DisplayName("The note is found by its natural key (can, ejealb, numalb)")
    void findsTheNoteByNaturalKey() {
        persistNote(2026, 42);

        Optional<SalesNoteEntity> found = repository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 42);

        assertThat(found).isPresent();
        assertThat(found.get().getId().getCan()).isEqualTo("B");
        assertThat(found.get().getId().getEjealb()).isEqualTo(2026);
        assertThat(found.get().getId().getNumalb()).isEqualTo(42);
    }

    @Test
    @DisplayName("An unknown natural key returns no note")
    void returnsNoNoteForAnUnknownNaturalKey() {
        persistNote(2026, 42);

        Optional<SalesNoteEntity> found = repository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 999);

        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("A note without an invoice number exists but is not invoiced")
    void aNoteWithoutAnInvoiceNumberIsNotInvoiced() {
        persistNote(2026, 42);

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb("B", 2026, 42);

        assertThat(status).isPresent();
        assertThat(status.get().invoiced()).isFalse();
        assertThat(status.get().invoiceNumber()).isZero();
        assertThat(status.get().total()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("A linked sale id does not make the note invoiced: only the invoice number counts")
    void aLinkedSaleIdAloneDoesNotMakeTheNoteInvoiced() {
        SalesNoteEntity note = persistNote(2026, 42);
        note.getAudit().setIdventa(987L);
        entityManager.flush();
        entityManager.clear();

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb("B", 2026, 42);

        assertThat(status).isPresent();
        assertThat(status.get().invoiced()).isFalse();
    }

    @Test
    @DisplayName("A note with an invoice number is invoiced and exposes the invoiced total")
    void aNoteWithAnInvoiceNumberIsInvoiced() {
        SalesNoteEntity note = persistNote(2026, 42);
        note.getBilling().setEjefac(2026);
        note.getBilling().setNumfac(987);
        note.getTotals().setTotfac(new BigDecimal("123.45"));
        entityManager.flush();
        entityManager.clear();

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb("B", 2026, 42);

        assertThat(status).isPresent();
        assertThat(status.get().invoiced()).isTrue();
        assertThat(status.get().invoiceNumber()).isEqualTo(987);
        assertThat(status.get().invoiceYear()).isEqualTo(2026);
        assertThat(status.get().total()).isEqualByComparingTo(new BigDecimal("123.45"));
    }

    @Test
    @DisplayName("An unknown note has no billing status")
    void anUnknownNoteHasNoBillingStatus() {
        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb("B", 2026, 999);

        assertThat(status).isEmpty();
    }

    @Test
    @DisplayName("The billing status is found by the full natural key, series included")
    void findsTheBillingStatusByTheFullNaturalKey() {
        persistNote(2026, 42, 2);

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac("B", 2026, 42, 2);

        assertThat(status).isPresent();
        assertThat(status.get().invoiceNumber()).isZero();
        assertThat(status.get().invoiced()).isFalse();
    }

    @Test
    @DisplayName("A note of another series does not appear in the billing status projection")
    void aNoteOfAnotherSeriesIsNotProjected() {
        persistNote(2026, 42, 1);

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac("B", 2026, 42, 2);

        assertThat(status).isEmpty();
    }

    @Test
    @DisplayName("The billing status of the full natural key is invoiced only when the invoice number is positive")
    void theBillingStatusOfTheFullNaturalKeyIsInvoicedWithAPositiveInvoiceNumber() {
        SalesNoteEntity note = persistNote(2026, 42, 1);
        note.getBilling().setEjefac(2026);
        note.getBilling().setNumfac(987);
        entityManager.flush();
        entityManager.clear();

        Optional<SalesNoteBillingStatus> status =
                repository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac("B", 2026, 42, 1);

        assertThat(status).isPresent();
        assertThat(status.get().invoiced()).isTrue();
        assertThat(status.get().invoiceNumber()).isEqualTo(987);
    }

    private SalesNoteEntity persistNote(int ejealb, int numalb) {
        return persistNote(ejealb, numalb, 1);
    }

    private SalesNoteEntity persistNote(int ejealb, int numalb, int serfac) {
        SalesNoteEntity note = new SalesNoteEntity();
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan("B");
        id.setEjealb(ejealb);
        id.setNumalb(numalb);
        note.setId(id);
        note.getIdentification().setSerfac(serfac);
        entityManager.persistAndFlush(note);
        return note;
    }
}
