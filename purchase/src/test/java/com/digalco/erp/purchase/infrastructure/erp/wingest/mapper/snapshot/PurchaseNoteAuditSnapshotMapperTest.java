package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.Channel;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteLineEntityMapper;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNoteAuditSnapshotMapper — the builder of the comparable snapshot of a note")
class PurchaseNoteAuditSnapshotMapperTest {

    private static final int EXERCISE = 2026;

    private static final int NOTE_NUMBER = 100;

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    private static final String CHANNEL = "B";

    private static final String PAYMENT_METHOD_CODE = "C1";

    private static final int PROVIDER_CODE = 42;

    // The 6 comparable columns of the header: the ones whose value comes from the payload.
    private static final List<AuditColumnKey> HEADER_COLUMNS = List.of(
            AuditColumnKey.PROVIDER_CODE, AuditColumnKey.PAYMENT_METHOD, AuditColumnKey.ISSUE_DATE,
            AuditColumnKey.TAX_BASE_1, AuditColumnKey.TAX_AMOUNT_1, AuditColumnKey.TOTAL_AMOUNT);

    // The 8 comparable columns of a line: the ones whose value comes from the payload.
    private static final List<AuditColumnKey> LINE_COLUMNS = List.of(
            AuditColumnKey.LINE_NUMBER, AuditColumnKey.ARTICLE_CODE, AuditColumnKey.LINE_DESCRIPTION,
            AuditColumnKey.ORDERED_QUANTITY, AuditColumnKey.SHIPPED_QUANTITY, AuditColumnKey.UNIT_PRICE,
            AuditColumnKey.UNIT_COST, AuditColumnKey.LINE_SUBTOTAL);

    @Test
    @DisplayName("The snapshot carries exactly the 6 comparable columns of the header")
    void snapshot_carries_exactly_the_comparable_columns_of_the_header() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().keySet()).containsExactlyElementsOf(HEADER_COLUMNS);
        assertThat(snapshot.columns()).hasSize(6);
    }

    @Test
    @DisplayName("The snapshot carries exactly the 8 comparable columns of every line")
    void snapshot_carries_exactly_the_comparable_columns_of_every_line() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines()).hasSize(1);
        AuditLineSnapshot line = snapshot.lines().get(0);
        assertThat(line.columns().keySet()).containsExactlyElementsOf(LINE_COLUMNS);
        assertThat(line.columns()).hasSize(8);
        assertThat(line.lineNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("Only the description of a line is truncatable")
    void only_the_description_of_a_line_is_truncatable() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_DESCRIPTION).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get(AuditColumnKey.PROVIDER_CODE).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.UNIT_PRICE).kind()).isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The amounts of the header are rendered at scale six")
    void the_amounts_of_the_header_are_rendered_at_scale_six() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.TAX_BASE_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_AMOUNT_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The quantities and the amounts of a line are rendered at scale six")
    void the_quantities_and_the_amounts_of_a_line_are_rendered_at_scale_six() {
        AuditLineSnapshot line = aSnapshot().lines().get(0);

        assertThat(line.columns().get(AuditColumnKey.ORDERED_QUANTITY).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.SHIPPED_QUANTITY).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.UNIT_PRICE).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.UNIT_COST).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.LINE_SUBTOTAL).value()).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The issue date is rendered as the day it belongs to")
    void the_issue_date_is_rendered_as_the_day_it_belongs_to() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.ISSUE_DATE).value()).isEqualTo("2026-03-01");
    }

    @Test
    @DisplayName("The document key carries the exercise as the ERP stores it")
    void the_document_key_carries_the_stored_two_digit_exercise() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.documentKey()).isEqualTo("26/000100");
    }

    @Test
    @DisplayName("An absent value is rendered as the string null")
    void an_absent_value_is_rendered_as_the_string_null() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L);
        entity.getTotals().setTotfac(null);
        entity.getCommercialConditions().setForpag(null);

        AuditSnapshot snapshot = PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, List.of());

        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).isEqualTo("null");
        assertThat(snapshot.columns().get(AuditColumnKey.PAYMENT_METHOD).value()).isEqualTo("null");
    }

    @Test
    @DisplayName("A description that the ERP truncated is reported as a warning")
    void a_description_that_the_erp_truncated_is_reported_as_a_warning() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L);
        PurchaseNoteLineEntity line = PurchaseNoteLineEntityMapper.toEntity(aNote().lines().get(0), aNote(), 0);
        line.getItem().setDesmod("raw material");
        AuditSnapshot expected = PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, List.of(line));

        PurchaseNoteEntity storedEntity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L);
        PurchaseNoteLineEntity storedLine = PurchaseNoteLineEntityMapper.toEntity(aNote().lines().get(0), aNote(), 0);
        storedLine.getItem().setDesmod("raw mate");
        AuditSnapshot actual = PurchaseNoteAuditSnapshotMapper.toSnapshot(storedEntity, List.of(storedLine));

        List<AuditDiscrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual);

        assertThat(discrepancies).hasSize(1);
        assertThat(discrepancies.get(0).severity()).isEqualTo(AuditDiscrepancySeverity.WARNING);
        assertThat(discrepancies.get(0).field()).isEqualTo(AuditColumnKey.LINE_DESCRIPTION);
    }

    private AuditSnapshot aSnapshot() {
        PurchaseNote note = aNote();
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(note, 0L);
        PurchaseNoteLineEntity line = PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, 0);
        return PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, List.of(line));
    }

    // A real note: the aggregate is never mocked, because its invariants are part of what the
    // builder has to reproduce.
    private static PurchaseNote aNote() {
        return PurchaseNote.create(
                PurchaseNoteId.create(EXERCISE, NOTE_NUMBER),
                Channel.create(CHANNEL),
                ISSUE_DATE,
                Code.create(PROVIDER_CODE),
                PaymentMethodCode.create(PAYMENT_METHOD_CODE),
                MonetaryAmount.create(new BigDecimal("50.00")),
                MonetaryAmount.create(new BigDecimal("10.50")),
                MonetaryAmount.create(new BigDecimal("60.50")),
                List.of(
                        PurchaseNoteLine.create(1, "ART-1", Quantity.create(new BigDecimal("2.000000")),
                                MonetaryAmount.create(new BigDecimal("15.00")),
                                MonetaryAmount.create(new BigDecimal("30.00")), "raw material"),
                        PurchaseNoteLine.create(2, "ART-2", Quantity.create(new BigDecimal("1.000000")),
                                MonetaryAmount.create(new BigDecimal("20.00")),
                                MonetaryAmount.create(new BigDecimal("20.00")), null)));
    }
}
