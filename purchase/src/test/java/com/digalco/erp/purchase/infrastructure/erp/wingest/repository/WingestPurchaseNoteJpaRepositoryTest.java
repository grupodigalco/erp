package com.digalco.erp.purchase.infrastructure.erp.wingest.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
@DisplayName("WingestPurchaseNoteJpaRepository — the read only query by issue date range")
class WingestPurchaseNoteJpaRepositoryTest {

    private static final String CHANNEL = "B";

    private static final int STORED_EXERCISE = 26;

    private static final long ID_COMPRA = 777L;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestPurchaseNoteJpaRepository repository;

    @Test
    @DisplayName("The range query returns only the rows inside the window, ordered by issue date")
    void findByIssueDateRange_returns_only_the_rows_inside_the_window() {
        persist(aNote(100, LocalDate.of(2026, 3, 1)));
        persist(aNote(200, LocalDate.of(2026, 3, 5)));
        persist(aNote(300, LocalDate.of(2026, 3, 6)));
        entityManager.flush();
        entityManager.clear();

        List<PurchaseNoteHeaderRow> rows = repository.findByIssueDateRange(CHANNEL,
                WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1)),
                WingestDateTranslator.exclusiveUpperBound(LocalDate.of(2026, 3, 5)));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).numalb()).isEqualTo(100);
        assertThat(rows.get(1).numalb()).isEqualTo(200);
    }

    @Test
    @DisplayName("The range query projects the six header columns of the row")
    void findByIssueDateRange_projects_the_six_header_columns() {
        persist(aNote(100, LocalDate.of(2026, 3, 1)));
        entityManager.flush();
        entityManager.clear();

        List<PurchaseNoteHeaderRow> rows = repository.findByIssueDateRange(CHANNEL,
                WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1)),
                WingestDateTranslator.exclusiveUpperBound(LocalDate.of(2026, 3, 1)));

        assertThat(rows).containsExactly(new PurchaseNoteHeaderRow(
                CHANNEL,
                STORED_EXERCISE,
                100,
                LocalDateTime.of(2026, 3, 1, 0, 0),
                42,
                new BigDecimal("36.300000")));
    }

    @Test
    @DisplayName("The range query ignores the rows of another channel")
    void findByIssueDateRange_ignores_the_rows_of_another_channel() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(100, LocalDate.of(2026, 3, 1)),
                ID_COMPRA);
        entity.getId().setCan("X");
        entityManager.persist(entity);
        entityManager.flush();
        entityManager.clear();

        List<PurchaseNoteHeaderRow> rows = repository.findByIssueDateRange(CHANNEL,
                WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1)),
                WingestDateTranslator.exclusiveUpperBound(LocalDate.of(2026, 3, 1)));

        assertThat(rows).isEmpty();
    }

    private void persist(PurchaseNote note) {
        entityManager.persist(PurchaseNoteEntityMapper.toEntity(note, ID_COMPRA));
    }

    private static PurchaseNote aNote(int number, LocalDate issueDate) {
        return PurchaseNote.create(
                PurchaseNoteId.create(STORED_EXERCISE, number),
                issueDate,
                Code.create(42),
                PaymentMethodCode.create("C1"),
                MonetaryAmount.create(new BigDecimal("30.00")),
                MonetaryAmount.create(new BigDecimal("6.30")),
                MonetaryAmount.create(new BigDecimal("36.30")),
                List.of(PurchaseNoteLine.create(1, "ART-1", Quantity.create(new BigDecimal("2.000000")),
                        MonetaryAmount.create(new BigDecimal("15.00")),
                        MonetaryAmount.create(new BigDecimal("30.00")), "raw material")));
    }
}
