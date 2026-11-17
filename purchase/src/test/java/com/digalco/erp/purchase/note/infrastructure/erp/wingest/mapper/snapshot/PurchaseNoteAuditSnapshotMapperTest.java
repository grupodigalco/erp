package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.PurchaseNoteMother;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteLineEntityMapper;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNoteAuditSnapshotMapper — the builder of the comparable snapshot of a note")
class PurchaseNoteAuditSnapshotMapperTest {

    private static final String PAYMENT_METHOD_CODE = "C1";

    // The 55 comparable columns of the header: every column of albfaccp whose value comes from
    // the payload of Datom.
    private static final List<AuditColumnKey> HEADER_COLUMNS = List.of(
            AuditColumnKey.EXERCISE,
            AuditColumnKey.PROVIDER_CODE,
            AuditColumnKey.BILLING_SERIES,
            AuditColumnKey.ISSUE_DATE,
            AuditColumnKey.ORDER_DATE,
            AuditColumnKey.PAYMENT_METHOD,
            AuditColumnKey.NUMBER_OF_PAYMENTS,
            AuditColumnKey.PAYMENT_PRIORITY,
            AuditColumnKey.FIRST_PAYMENT_DAY,
            AuditColumnKey.SECOND_PAYMENT_DAY,
            AuditColumnKey.COMMERCIAL_AGENT,
            AuditColumnKey.CARRIER_CODE,
            AuditColumnKey.SHIPPING_TYPE,
            AuditColumnKey.SHIPPING_AMOUNT,
            AuditColumnKey.TRACKING_NUMBER,
            AuditColumnKey.WEIGHT,
            AuditColumnKey.ORDER_REFERENCE,
            AuditColumnKey.PUBLIC_OBSERVATIONS,
            AuditColumnKey.INTERNAL_OBSERVATIONS,
            AuditColumnKey.VAT_REGIME,
            AuditColumnKey.TAX_RATE_1,
            AuditColumnKey.TAX_RATE_2,
            AuditColumnKey.TAX_RATE_3,
            AuditColumnKey.TAX_RATE_4,
            AuditColumnKey.TAX_RATE_5,
            AuditColumnKey.CURRENCY_CODE,
            AuditColumnKey.EXCHANGE_RATE,
            AuditColumnKey.TAX_BASE_1,
            AuditColumnKey.TAX_BASE_2,
            AuditColumnKey.TAX_BASE_3,
            AuditColumnKey.TAX_BASE_4,
            AuditColumnKey.TAX_BASE_5,
            AuditColumnKey.TAX_AMOUNT_1,
            AuditColumnKey.TAX_AMOUNT_2,
            AuditColumnKey.TAX_AMOUNT_3,
            AuditColumnKey.TAX_AMOUNT_4,
            AuditColumnKey.TAX_AMOUNT_5,
            AuditColumnKey.WITHHOLDING_RATE,
            AuditColumnKey.WITHHOLDING_TAX_BASE,
            AuditColumnKey.WITHHOLDING_TAX_AMOUNT,
            AuditColumnKey.TOTAL_AMOUNT,
            AuditColumnKey.FOREIGN_CURRENCY_TOTAL,
            AuditColumnKey.FOREIGN_CURRENCY_EXPENSE,
            AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_AMOUNT,
            AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_BASE,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_1,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_2,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_3,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_4,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_5,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_1,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_2,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_3,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_4,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_5);

    // The 15 comparable columns of a line: every column of albfaclp whose value comes from the
    // payload of Datom.
    private static final List<AuditColumnKey> LINE_COLUMNS = List.of(
            AuditColumnKey.LINE_NUMBER,
            AuditColumnKey.ARTICLE_CODE,
            AuditColumnKey.LINE_DESCRIPTION,
            AuditColumnKey.ORDERED_QUANTITY,
            AuditColumnKey.SHIPPED_QUANTITY,
            AuditColumnKey.UNIT_PRICE,
            AuditColumnKey.UNIT_COST,
            AuditColumnKey.DISCOUNT_PERCENTAGE,
            AuditColumnKey.LINE_SUBTOTAL,
            AuditColumnKey.ARTICLE_VAT_TYPE,
            AuditColumnKey.LINE_ENTRY_DATE,
            AuditColumnKey.LINE_WEIGHT,
            AuditColumnKey.SERIAL_NUMBERS,
            AuditColumnKey.FOREIGN_CURRENCY_UNIT_PRICE,
            AuditColumnKey.FOREIGN_CURRENCY_SUBTOTAL);

    @Test
    @DisplayName("The snapshot carries exactly the 55 comparable columns of the header")
    void snapshot_carries_exactly_the_comparable_columns_of_the_header() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().keySet()).containsExactlyElementsOf(HEADER_COLUMNS);
        assertThat(snapshot.columns()).hasSize(55);
    }

    @Test
    @DisplayName("The snapshot carries exactly the 15 comparable columns of every line")
    void snapshot_carries_exactly_the_comparable_columns_of_every_line() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines()).hasSize(2);
        for (AuditLineSnapshot line : snapshot.lines()) {
            assertThat(line.columns().keySet()).containsExactlyElementsOf(LINE_COLUMNS);
            assertThat(line.columns()).hasSize(15);
        }
        assertThat(snapshot.lines().get(0).lineNumber()).isEqualTo(1);
        assertThat(snapshot.lines().get(1).lineNumber()).isEqualTo(2);
    }

    @Test
    @DisplayName("Only the columns the writer truncates are truncatable")
    void only_the_columns_the_writer_truncates_are_truncatable() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.SHIPPING_TYPE).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.TRACKING_NUMBER).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.ORDER_REFERENCE).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_DESCRIPTION).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get(AuditColumnKey.PROVIDER_CODE).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get(AuditColumnKey.COMMERCIAL_AGENT).kind())
                .isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.UNIT_PRICE).kind())
                .isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The amounts of the header are rendered at scale six")
    void the_amounts_of_the_header_are_rendered_at_scale_six() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.TAX_BASE_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_AMOUNT_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.SHIPPING_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.WEIGHT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.FOREIGN_CURRENCY_TOTAL).value())
                .matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The VAT rates are rendered at scale three")
    void the_vat_rates_are_rendered_at_scale_three() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_1).value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_5).value()).matches("-?\\d+\\.\\d{3}");
    }

    @Test
    @DisplayName("The withholding rate is rendered at scale two")
    void the_withholding_rate_is_rendered_at_scale_two() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.WITHHOLDING_RATE).value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The exchange rate is rendered at scale eight")
    void the_exchange_rate_is_rendered_at_scale_eight() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.EXCHANGE_RATE).value()).matches("-?\\d+\\.\\d{8}");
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
        assertThat(line.columns().get(AuditColumnKey.LINE_WEIGHT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.FOREIGN_CURRENCY_UNIT_PRICE).value())
                .matches("-?\\d+\\.\\d{6}");
        assertThat(line.columns().get(AuditColumnKey.FOREIGN_CURRENCY_SUBTOTAL).value())
                .matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The discount percentage of a line is rendered at scale two")
    void the_discount_percentage_of_a_line_is_rendered_at_scale_two() {
        AuditLineSnapshot line = aSnapshot().lines().get(0);

        assertThat(line.columns().get(AuditColumnKey.DISCOUNT_PERCENTAGE).value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The issue date is rendered as the day it belongs to")
    void the_issue_date_is_rendered_as_the_day_it_belongs_to() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.ISSUE_DATE).value()).isEqualTo("2026-03-01");
    }

    @Test
    @DisplayName("The order date of the header and the entry date of a line are rendered as their day")
    void the_order_date_and_the_line_entry_date_are_rendered_as_their_day() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.ORDER_DATE).value()).isEqualTo("2026-03-01");
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_ENTRY_DATE).value())
                .isEqualTo("2026-03-01");
    }

    @Test
    @DisplayName("The serial numbers of a line are rendered as an ordered set")
    void the_serial_numbers_of_a_line_are_rendered_as_an_ordered_set() {
        AuditSnapshot snapshot = aSnapshotOf(PurchaseNoteMother.aRichNote());

        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.SERIAL_NUMBERS).value())
                .isEqualTo("SN-1,SN-2");
    }

    @Test
    @DisplayName("The commercial agent is rendered as the code of the catalogue of the ERP")
    void the_commercial_agent_is_rendered_as_the_code_of_the_catalogue() {
        AuditSnapshot snapshot = aSnapshotOf(PurchaseNoteMother.aRichNote());

        assertThat(snapshot.columns().get(AuditColumnKey.COMMERCIAL_AGENT).value()).isEqualTo("102");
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
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L, PAYMENT_METHOD_CODE);
        entity.getTotals().setTotfac(null);
        entity.getCommercialConditions().setForpag(null);

        AuditSnapshot snapshot = PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, List.of());

        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).isEqualTo("null");
        assertThat(snapshot.columns().get(AuditColumnKey.PAYMENT_METHOD).value()).isEqualTo("null");
    }

    @Test
    @DisplayName("A description that the ERP truncated is reported as a warning")
    void a_description_that_the_erp_truncated_is_reported_as_a_warning() {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L, PAYMENT_METHOD_CODE);
        PurchaseNoteLineEntity line = PurchaseNoteLineEntityMapper.toEntity(aNote().lines().get(0), aNote(), 0);
        line.getItem().setDesmod("raw material");
        AuditSnapshot expected = PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, List.of(line));

        PurchaseNoteEntity storedEntity = PurchaseNoteEntityMapper.toEntity(aNote(), 0L, PAYMENT_METHOD_CODE);
        PurchaseNoteLineEntity storedLine = PurchaseNoteLineEntityMapper.toEntity(aNote().lines().get(0), aNote(), 0);
        storedLine.getItem().setDesmod("raw mate");
        AuditSnapshot actual = PurchaseNoteAuditSnapshotMapper.toSnapshot(storedEntity, List.of(storedLine));

        List<AuditDiscrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual);

        assertThat(discrepancies).hasSize(1);
        assertThat(discrepancies.get(0).severity()).isEqualTo(AuditDiscrepancySeverity.WARNING);
        assertThat(discrepancies.get(0).field()).isEqualTo(AuditColumnKey.LINE_DESCRIPTION);
    }

    @Test
    @DisplayName("The snapshot of a note survives the round trip through the ERP")
    void the_snapshot_of_a_note_survives_the_round_trip_through_the_erp() {
        PurchaseNote note = PurchaseNoteMother.aRichNote();

        AuditSnapshot expected = aSnapshotOf(note);
        AuditSnapshot actual = aSnapshotOf(theNoteRehydratedFromTheErp(note));

        assertThat(AuditSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    private AuditSnapshot aSnapshot() {
        return aSnapshotOf(aNote());
    }

    private AuditSnapshot aSnapshotOf(PurchaseNote note) {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(note, 0L, PAYMENT_METHOD_CODE);
        List<PurchaseNoteLineEntity> lines = new ArrayList<>();
        for (PurchaseNoteLine line : note.lines()) {
            lines.add(PurchaseNoteLineEntityMapper.toEntity(line, note, 0));
        }
        return PurchaseNoteAuditSnapshotMapper.toSnapshot(entity, lines);
    }

    // The note as the ERP would give it back: the header and its lines are rehydrated from the
    // stored rows, exactly like the read path of the gateway does it.
    private PurchaseNote theNoteRehydratedFromTheErp(PurchaseNote note) {
        PurchaseNoteEntity entity = PurchaseNoteEntityMapper.toEntity(note, 0L, PAYMENT_METHOD_CODE);
        PurchaseNote header = PurchaseNoteEntityMapper.toDomain(entity);
        List<PurchaseNoteLine> lines = new ArrayList<>();
        for (PurchaseNoteLine line : note.lines()) {
            lines.add(PurchaseNoteLineEntityMapper.toDomain(
                    PurchaseNoteLineEntityMapper.toEntity(line, note, 0),
                    note.currency().currency(),
                    note.currency().exchangeRate().rate(),
                    header.taxConfiguration()));
        }
        return PurchaseNoteEntityMapper.withLines(header, lines);
    }

    // A real note: the aggregate is never mocked, because its invariants are part of what the
    // builder has to reproduce.
    private static PurchaseNote aNote() {
        return PurchaseNoteMother.aNote();
    }
}
