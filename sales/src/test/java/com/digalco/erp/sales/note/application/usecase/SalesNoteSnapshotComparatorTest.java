package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.digalco.erp.sales.note.application.dto.DiscrepancyCode;
import com.digalco.erp.sales.note.application.dto.DiscrepancyScope;
import com.digalco.erp.sales.note.application.dto.DiscrepancySeverity;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNoteSnapshotComparator (RF-7d sales note consistency audit)")
class SalesNoteSnapshotComparatorTest {

    private static final String DOCUMENT_KEY = "2026/000123";

    @Test
    @DisplayName("produces no discrepancies when both snapshots are identical")
    void identical_snapshots_produce_no_discrepancies() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports a header field mismatch when a column holds a different value")
    void header_column_with_different_values_produces_a_field_mismatch() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("CODCLI", "00002"), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.HEADER_FIELD_MISMATCH,
                        DiscrepancyScope.HEADER,
                        null,
                        "CODCLI",
                        "00001",
                        "00002",
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a header field mismatch without actual value when the column is absent")
    void header_column_absent_from_the_actual_snapshot_produces_a_field_mismatch_with_no_actual_value() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.HEADER_FIELD_MISMATCH,
                        DiscrepancyScope.HEADER,
                        "CODCLI",
                        "00001",
                        null,
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a header field mismatch without expected value when the column is only in the actual snapshot")
    void header_column_present_only_in_the_actual_snapshot_produces_a_field_mismatch_with_no_expected_value() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("SERFAC", "A1"), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.HEADER_FIELD_MISMATCH,
                        DiscrepancyScope.HEADER,
                        "SERFAC",
                        null,
                        "A1",
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports an exact header column difference as an error")
    void exact_header_column_difference_is_reported_as_an_error() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001", AuditColumnKind.EXACT), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("CODCLI", "00002", AuditColumnKind.EXACT), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(SalesNoteDiscrepancyDto::severity)
                .containsExactly(DiscrepancySeverity.ERROR);
    }

    @Test
    @DisplayName("reports a truncatable header column difference as a warning")
    void truncatable_header_column_difference_is_reported_as_a_warning() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("SUPED", "SEDE-1", AuditColumnKind.TRUNCATABLE), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("SUPED", "SEDE-2", AuditColumnKind.TRUNCATABLE), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(SalesNoteDiscrepancyDto::severity)
                .containsExactly(DiscrepancySeverity.WARNING);
    }

    @Test
    @DisplayName("ignores a header column that differs only in surrounding whitespace")
    void header_column_differing_only_in_surrounding_whitespace_is_not_a_discrepancy() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("CODCLI", "  00001  "), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports a missing line when the expected line is absent from the actual snapshot")
    void line_absent_from_the_actual_snapshot_produces_a_line_missing_discrepancy() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, "CANPED", "01")));
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.LINE_MISSING_IN_ERP,
                        DiscrepancyScope.LINE,
                        3,
                        null,
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports an unexpected line when the actual snapshot holds a line Datom did not send")
    void line_present_only_in_the_actual_snapshot_produces_a_line_unexpected_discrepancy() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(7, "CANPED", "01")));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.LINE_UNEXPECTED_IN_ERP,
                        DiscrepancyScope.LINE,
                        7,
                        null,
                        DiscrepancySeverity.WARNING));
    }

    @Test
    @DisplayName("names the line field mismatch after its line number")
    void line_column_with_different_values_produces_a_line_field_mismatch_named_by_its_line_number() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, "CANPED", "01")));
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, "CANPED", "02")));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.LINE_FIELD_MISMATCH,
                        DiscrepancyScope.LINE,
                        3,
                        "lines[3].CANPED",
                        "01",
                        "02",
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("matches lines by line number and not by position")
    void lines_are_matched_by_line_number_and_not_by_position() {
        SalesNoteAuditSnapshot expected = snapshot(
                DOCUMENT_KEY, Map.of(), List.of(line(1, "CANPED", "01"), line(2, "CANPED", "02")));
        SalesNoteAuditSnapshot actual = snapshot(
                DOCUMENT_KEY, Map.of(), List.of(line(2, "CANPED", "02"), line(1, "CANPED", "01")));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports the document key of the expected snapshot")
    void discrepancies_report_the_document_key_of_the_expected_snapshot() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "00001"), List.of());
        SalesNoteAuditSnapshot actual = snapshot("2026/000999", columns("CODCLI", "00002"), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(SalesNoteDiscrepancyDto::documentKey)
                .containsExactly(DOCUMENT_KEY);
    }

    @Test
    @DisplayName("reports the header discrepancies before the line discrepancies")
    void header_discrepancies_are_reported_before_line_discrepancies() {
        SalesNoteAuditSnapshot expected = snapshot(
                DOCUMENT_KEY, columns("CODCLI", "00001"), List.of(line(3, "CANPED", "01")));
        SalesNoteAuditSnapshot actual = snapshot(
                DOCUMENT_KEY, columns("CODCLI", "00002"), List.of(line(3, "CANPED", "02")));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(SalesNoteDiscrepancyDto::code)
                .containsExactly(
                        DiscrepancyCode.HEADER_FIELD_MISMATCH,
                        DiscrepancyCode.LINE_FIELD_MISMATCH);
    }

    @Test
    @DisplayName("reports the normalized expected value when the column is absent from the actual snapshot")
    void absent_header_column_reports_the_normalized_expected_value() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "  00001  "), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue)
                .containsExactly(tuple("CODCLI", "00001", null));
    }

    @Test
    @DisplayName("reports the normalized values when a header column differs")
    void header_mismatch_reports_the_normalized_values() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, columns("CODCLI", "  00001  "), List.of());
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, columns("CODCLI", "  00002  "), List.of());

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue)
                .containsExactly(tuple("00001", "00002"));
    }

    @Test
    @DisplayName("reports an absent line column as an error")
    void line_column_absent_from_the_actual_line_is_reported_as_an_error() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, "CANPED", "01")));
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3)));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.LINE_FIELD_MISMATCH,
                        3,
                        "lines[3].CANPED",
                        "01",
                        null,
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a line column only present in the actual line as an error")
    void line_column_present_only_in_the_actual_line_is_reported_as_an_error() {
        SalesNoteAuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3)));
        SalesNoteAuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, "CANPED", "02")));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DiscrepancyCode.LINE_FIELD_MISMATCH,
                        3,
                        "lines[3].CANPED",
                        null,
                        "02",
                        DiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a truncatable line column difference as a warning")
    void truncatable_line_column_difference_is_reported_as_a_warning() {
        SalesNoteAuditSnapshot expected = snapshot(
                DOCUMENT_KEY, Map.of(), List.of(line(3, "DESMOD", "SEDE-1", AuditColumnKind.TRUNCATABLE)));
        SalesNoteAuditSnapshot actual = snapshot(
                DOCUMENT_KEY, Map.of(), List.of(line(3, "DESMOD", "SEDE-2", AuditColumnKind.TRUNCATABLE)));

        assertThat(SalesNoteSnapshotComparator.compare(expected, actual))
                .extracting(SalesNoteDiscrepancyDto::severity)
                .containsExactly(DiscrepancySeverity.WARNING);
    }

    private static Map<String, SalesNoteAuditColumn> columns(String name, String value) {
        return columns(name, value, AuditColumnKind.EXACT);
    }

    private static Map<String, SalesNoteAuditColumn> columns(
            String name, String value, AuditColumnKind kind) {
        Map<String, SalesNoteAuditColumn> columns = new LinkedHashMap<>();
        columns.put(name, new SalesNoteAuditColumn(value, kind));
        return columns;
    }

    private static SalesNoteLineAuditSnapshot line(int lineNumber, String name, String value) {
        return new SalesNoteLineAuditSnapshot(lineNumber, columns(name, value));
    }

    private static SalesNoteLineAuditSnapshot line(int lineNumber) {
        return new SalesNoteLineAuditSnapshot(lineNumber, Map.of());
    }

    private static SalesNoteLineAuditSnapshot line(
            int lineNumber, String name, String value, AuditColumnKind kind) {
        return new SalesNoteLineAuditSnapshot(lineNumber, columns(name, value, kind));
    }

    private static SalesNoteAuditSnapshot snapshot(
            String documentKey, Map<String, SalesNoteAuditColumn> columns, List<SalesNoteLineAuditSnapshot> lines) {
        return new SalesNoteAuditSnapshot(documentKey, columns, lines);
    }
}
