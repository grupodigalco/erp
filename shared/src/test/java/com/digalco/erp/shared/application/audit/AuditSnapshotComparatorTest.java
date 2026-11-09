package com.digalco.erp.shared.application.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AuditSnapshotComparator (shared consistency audit engine)")
class AuditSnapshotComparatorTest {

    private static final String DOCUMENT_KEY = "2026/000123";

    @Test
    @DisplayName("produces no discrepancies when both snapshots are identical")
    void identical_snapshots_produce_no_discrepancies() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports a header field mismatch when a column holds a different value")
    void header_column_with_different_values_produces_a_field_mismatch() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002"), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        AuditColumnKey.CUSTOMER_CODE,
                        "00001",
                        "00002",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a header field mismatch without actual value when the column is absent")
    void header_column_absent_from_the_actual_snapshot_produces_a_field_mismatch_with_no_actual_value() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyScope.HEADER,
                        AuditColumnKey.CUSTOMER_CODE,
                        "00001",
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a header field mismatch without expected value when the column is only in the actual snapshot")
    void header_column_present_only_in_the_actual_snapshot_produces_a_field_mismatch_with_no_expected_value() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.BILLING_SERIES, "A1"), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyScope.HEADER,
                        AuditColumnKey.BILLING_SERIES,
                        null,
                        "A1",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports an exact header column difference as an error")
    void exact_header_column_difference_is_reported_as_an_error() {
        AuditSnapshot expected = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001", AuditColumnKind.EXACT), List.of());
        AuditSnapshot actual = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002", AuditColumnKind.EXACT), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(AuditDiscrepancy::severity)
                .containsExactly(AuditDiscrepancySeverity.ERROR);
    }

    @Test
    @DisplayName("reports a truncatable header column difference as a warning")
    void truncatable_header_column_difference_is_reported_as_a_warning() {
        AuditSnapshot expected = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.ORDER_REFERENCE, "SEDE-1", AuditColumnKind.TRUNCATABLE), List.of());
        AuditSnapshot actual = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.ORDER_REFERENCE, "SEDE-2", AuditColumnKind.TRUNCATABLE), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(AuditDiscrepancy::severity)
                .containsExactly(AuditDiscrepancySeverity.WARNING);
    }

    @Test
    @DisplayName("ignores a header column that differs only in surrounding whitespace")
    void header_column_differing_only_in_surrounding_whitespace_is_not_a_discrepancy() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "  00001  "), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports a missing line when the expected line is absent from the actual snapshot")
    void line_absent_from_the_actual_snapshot_produces_a_line_missing_discrepancy() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01")));
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_MISSING_IN_ERP,
                        AuditDiscrepancyScope.LINE,
                        3,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports an unexpected line when the actual snapshot holds a line Datom did not send")
    void line_present_only_in_the_actual_snapshot_produces_a_line_unexpected_discrepancy() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(7, AuditColumnKey.ORDERED_QUANTITY, "01")));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_UNEXPECTED_IN_ERP,
                        AuditDiscrepancyScope.LINE,
                        7,
                        null,
                        AuditDiscrepancySeverity.WARNING));
    }

    @Test
    @DisplayName("names the line field mismatch after its line number")
    void line_column_with_different_values_produces_a_line_field_mismatch_named_by_its_line_number() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01")));
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "02")));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::scope,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                        AuditDiscrepancyScope.LINE,
                        3,
                        AuditColumnKey.ORDERED_QUANTITY,
                        "01",
                        "02",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("matches lines by line number and not by position")
    void lines_are_matched_by_line_number_and_not_by_position() {
        AuditSnapshot expected = snapshot(
                DOCUMENT_KEY, Map.of(),
                List.of(line(1, AuditColumnKey.ORDERED_QUANTITY, "01"), line(2, AuditColumnKey.ORDERED_QUANTITY, "02")));
        AuditSnapshot actual = snapshot(
                DOCUMENT_KEY, Map.of(),
                List.of(line(2, AuditColumnKey.ORDERED_QUANTITY, "02"), line(1, AuditColumnKey.ORDERED_QUANTITY, "01")));

        assertThat(AuditSnapshotComparator.compare(expected, actual)).isEmpty();
    }

    @Test
    @DisplayName("reports the document key of the expected snapshot")
    void discrepancies_report_the_document_key_of_the_expected_snapshot() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of());
        AuditSnapshot actual = snapshot("2026/000999", columns(AuditColumnKey.CUSTOMER_CODE, "00002"), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(AuditDiscrepancy::documentKey)
                .containsExactly(DOCUMENT_KEY);
    }

    @Test
    @DisplayName("reports the header discrepancies before the line discrepancies")
    void header_discrepancies_are_reported_before_line_discrepancies() {
        AuditSnapshot expected = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"),
                List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01")));
        AuditSnapshot actual = snapshot(
                DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002"),
                List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "02")));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(AuditDiscrepancy::code)
                .containsExactly(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH);
    }

    @Test
    @DisplayName("reports the normalized expected value when the column is absent from the actual snapshot")
    void absent_header_column_reports_the_normalized_expected_value() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "  00001  "), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue)
                .containsExactly(tuple(AuditColumnKey.CUSTOMER_CODE, "00001", null));
    }

    @Test
    @DisplayName("reports the normalized values when a header column differs")
    void header_mismatch_reports_the_normalized_values() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "  00001  "), List.of());
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "  00002  "), List.of());

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue)
                .containsExactly(tuple("00001", "00002"));
    }

    @Test
    @DisplayName("reports an absent line column as an error")
    void line_column_absent_from_the_actual_line_is_reported_as_an_error() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01")));
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3)));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                        3,
                        AuditColumnKey.ORDERED_QUANTITY,
                        "01",
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a line column only present in the actual line as an error")
    void line_column_present_only_in_the_actual_line_is_reported_as_an_error() {
        AuditSnapshot expected = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3)));
        AuditSnapshot actual = snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "02")));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(
                        AuditDiscrepancy::code,
                        AuditDiscrepancy::lineNumber,
                        AuditDiscrepancy::field,
                        AuditDiscrepancy::expectedValue,
                        AuditDiscrepancy::actualValue,
                        AuditDiscrepancy::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                        3,
                        AuditColumnKey.ORDERED_QUANTITY,
                        null,
                        "02",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a truncatable line column difference as a warning")
    void truncatable_line_column_difference_is_reported_as_a_warning() {
        AuditSnapshot expected = snapshot(
                DOCUMENT_KEY, Map.of(),
                List.of(line(3, AuditColumnKey.LINE_DESCRIPTION, "SEDE-1", AuditColumnKind.TRUNCATABLE)));
        AuditSnapshot actual = snapshot(
                DOCUMENT_KEY, Map.of(),
                List.of(line(3, AuditColumnKey.LINE_DESCRIPTION, "SEDE-2", AuditColumnKind.TRUNCATABLE)));

        assertThat(AuditSnapshotComparator.compare(expected, actual))
                .extracting(AuditDiscrepancy::severity)
                .containsExactly(AuditDiscrepancySeverity.WARNING);
    }

    @Test
    @DisplayName("renders the public field of a header discrepancy as the semantic column key")
    void header_discrepancy_label_is_the_semantic_column_key() {
        AuditDiscrepancy discrepancy = new AuditDiscrepancy(
                DOCUMENT_KEY,
                AuditDiscrepancyScope.HEADER,
                null,
                AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                AuditColumnKey.CUSTOMER_CODE,
                "00001",
                "00002",
                AuditDiscrepancySeverity.ERROR);

        assertThat(AuditFieldLabel.of(discrepancy)).isEqualTo("CUSTOMER_CODE");
    }

    @Test
    @DisplayName("renders the public field of a line discrepancy prefixed with its line number")
    void line_discrepancy_label_is_prefixed_with_the_line_number() {
        AuditDiscrepancy discrepancy = new AuditDiscrepancy(
                DOCUMENT_KEY,
                AuditDiscrepancyScope.LINE,
                3,
                AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                AuditColumnKey.ARTICLE_CODE,
                "ART-1",
                "ART-2",
                AuditDiscrepancySeverity.ERROR);

        assertThat(AuditFieldLabel.of(discrepancy)).isEqualTo("lines[3].ARTICLE_CODE");
    }

    @Test
    @DisplayName("renders no public field when the discrepancy has no column")
    void discrepancy_without_column_renders_no_field() {
        AuditDiscrepancy discrepancy = new AuditDiscrepancy(
                DOCUMENT_KEY,
                AuditDiscrepancyScope.LINE,
                3,
                AuditDiscrepancyCode.LINE_MISSING_IN_ERP,
                null,
                null,
                null,
                AuditDiscrepancySeverity.ERROR);

        assertThat(AuditFieldLabel.of(discrepancy)).isNull();
    }

    private static Map<AuditColumnKey, AuditColumn> columns(AuditColumnKey key, String value) {
        return columns(key, value, AuditColumnKind.EXACT);
    }

    private static Map<AuditColumnKey, AuditColumn> columns(
            AuditColumnKey key, String value, AuditColumnKind kind) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(key, new AuditColumn(value, kind));
        return columns;
    }

    private static AuditLineSnapshot line(int lineNumber, AuditColumnKey key, String value) {
        return new AuditLineSnapshot(lineNumber, columns(key, value));
    }

    private static AuditLineSnapshot line(int lineNumber) {
        return new AuditLineSnapshot(lineNumber, Map.of());
    }

    private static AuditLineSnapshot line(
            int lineNumber, AuditColumnKey key, String value, AuditColumnKind kind) {
        return new AuditLineSnapshot(lineNumber, columns(key, value, kind));
    }

    private static AuditSnapshot snapshot(
            String documentKey, Map<AuditColumnKey, AuditColumn> columns, List<AuditLineSnapshot> lines) {
        return new AuditSnapshot(documentKey, columns, lines);
    }
}
