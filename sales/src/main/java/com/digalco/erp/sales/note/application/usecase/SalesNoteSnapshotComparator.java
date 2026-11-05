package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.DiscrepancyCode;
import com.digalco.erp.sales.note.application.dto.DiscrepancyScope;
import com.digalco.erp.sales.note.application.dto.DiscrepancySeverity;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class SalesNoteSnapshotComparator {

    private SalesNoteSnapshotComparator() {
    }

    // The snapshot values are already normalized by their producer: amounts at scale 6 in base
    // currency, dates as LocalDate, SERIE as a sorted set, COMENTAR as a decoded hierarchy envelope
    // and text already truncated by the writer. This comparator never re-normalizes, it only
    // strips the surrounding whitespace of SQL Server char(n) padding.
    public static List<SalesNoteDiscrepancyDto> compare(SalesNoteAuditSnapshot expected,
                                                         SalesNoteAuditSnapshot actual) {
        List<SalesNoteDiscrepancyDto> discrepancies = new ArrayList<>();
        discrepancies.addAll(headerDiscrepancies(expected, actual));
        discrepancies.addAll(lineDiscrepancies(expected, actual));
        return List.copyOf(discrepancies);
    }

    // NOTE_MISSING_IN_ERP and NOTE_UNEXPECTED_IN_ERP are note level structural checks and belong
    // to the use cases, not to this comparator.
    private static List<SalesNoteDiscrepancyDto> headerDiscrepancies(SalesNoteAuditSnapshot expected,
                                                                     SalesNoteAuditSnapshot actual) {
        List<SalesNoteDiscrepancyDto> discrepancies = new ArrayList<>();
        for (Map.Entry<String, SalesNoteAuditColumn> entry : expected.columns().entrySet()) {
            String name = entry.getKey();
            SalesNoteAuditColumn expectedColumn = entry.getValue();
            SalesNoteAuditColumn actualColumn = actual.columns().get(name);
            if (actualColumn == null) {
                discrepancies.add(headerMismatch(expected.documentKey(), name, normalized(expectedColumn.value()), null,
                        DiscrepancySeverity.ERROR));
                continue;
            }
            String expectedValue = normalized(expectedColumn.value());
            String actualValue = normalized(actualColumn.value());
            if (!Objects.equals(expectedValue, actualValue)) {
                discrepancies.add(headerMismatch(expected.documentKey(), name, expectedValue, actualValue,
                        severityOf(expectedColumn)));
            }
        }
        for (Map.Entry<String, SalesNoteAuditColumn> entry : actual.columns().entrySet()) {
            if (expected.columns().containsKey(entry.getKey())) {
                continue;
            }
            discrepancies.add(headerMismatch(expected.documentKey(), entry.getKey(), null,
                    normalized(entry.getValue().value()), DiscrepancySeverity.ERROR));
        }
        return discrepancies;
    }

    private static List<SalesNoteDiscrepancyDto> lineDiscrepancies(SalesNoteAuditSnapshot expected,
                                                                    SalesNoteAuditSnapshot actual) {
        List<SalesNoteDiscrepancyDto> discrepancies = new ArrayList<>();
        Map<Integer, SalesNoteLineAuditSnapshot> actualLines = new LinkedHashMap<>();
        for (SalesNoteLineAuditSnapshot actualLine : actual.lines()) {
            actualLines.put(actualLine.lineNumber(), actualLine);
        }
        for (SalesNoteLineAuditSnapshot expectedLine : expected.lines()) {
            int lineNumber = expectedLine.lineNumber();
            SalesNoteLineAuditSnapshot actualLine = actualLines.get(lineNumber);
            if (actualLine == null) {
                discrepancies.add(lineDiscrepancy(expected.documentKey(), DiscrepancyCode.LINE_MISSING_IN_ERP,
                        lineNumber, null, null, null, DiscrepancySeverity.ERROR));
                continue;
            }
            discrepancies.addAll(lineColumnDiscrepancies(expected.documentKey(), expectedLine, actualLine));
        }
        Set<Integer> expectedLineNumbers = new HashSet<>();
        for (SalesNoteLineAuditSnapshot expectedLine : expected.lines()) {
            expectedLineNumbers.add(expectedLine.lineNumber());
        }
        for (SalesNoteLineAuditSnapshot actualLine : actual.lines()) {
            if (expectedLineNumbers.contains(actualLine.lineNumber())) {
                continue;
            }
            discrepancies.add(lineDiscrepancy(expected.documentKey(), DiscrepancyCode.LINE_UNEXPECTED_IN_ERP,
                    actualLine.lineNumber(), null, null, null, DiscrepancySeverity.WARNING));
        }
        return discrepancies;
    }

    private static List<SalesNoteDiscrepancyDto> lineColumnDiscrepancies(String documentKey,
                                                                          SalesNoteLineAuditSnapshot expectedLine,
                                                                          SalesNoteLineAuditSnapshot actualLine) {
        List<SalesNoteDiscrepancyDto> discrepancies = new ArrayList<>();
        int lineNumber = expectedLine.lineNumber();
        for (Map.Entry<String, SalesNoteAuditColumn> entry : expectedLine.columns().entrySet()) {
            String name = entry.getKey();
            SalesNoteAuditColumn expectedColumn = entry.getValue();
            SalesNoteAuditColumn actualColumn = actualLine.columns().get(name);
            String field = lineField(lineNumber, name);
            if (actualColumn == null) {
                discrepancies.add(lineDiscrepancy(documentKey, DiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber, field,
                        normalized(expectedColumn.value()), null, DiscrepancySeverity.ERROR));
                continue;
            }
            String expectedValue = normalized(expectedColumn.value());
            String actualValue = normalized(actualColumn.value());
            if (!Objects.equals(expectedValue, actualValue)) {
                discrepancies.add(lineDiscrepancy(documentKey, DiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber, field,
                        expectedValue, actualValue, severityOf(expectedColumn)));
            }
        }
        for (Map.Entry<String, SalesNoteAuditColumn> entry : actualLine.columns().entrySet()) {
            if (expectedLine.columns().containsKey(entry.getKey())) {
                continue;
            }
            discrepancies.add(lineDiscrepancy(documentKey, DiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber,
                    lineField(lineNumber, entry.getKey()), null, normalized(entry.getValue().value()),
                    DiscrepancySeverity.ERROR));
        }
        return discrepancies;
    }

    private static DiscrepancySeverity severityOf(SalesNoteAuditColumn column) {
        return column.kind() == AuditColumnKind.TRUNCATABLE
                ? DiscrepancySeverity.WARNING
                : DiscrepancySeverity.ERROR;
    }

    private static SalesNoteDiscrepancyDto headerMismatch(String documentKey, String field, String expectedValue,
                                                           String actualValue, DiscrepancySeverity severity) {
        return new SalesNoteDiscrepancyDto(documentKey, DiscrepancyScope.HEADER, null,
                DiscrepancyCode.HEADER_FIELD_MISMATCH, field, expectedValue, actualValue, severity);
    }

    private static SalesNoteDiscrepancyDto lineDiscrepancy(String documentKey, DiscrepancyCode code, int lineNumber,
                                                            String field, String expectedValue, String actualValue,
                                                            DiscrepancySeverity severity) {
        return new SalesNoteDiscrepancyDto(documentKey, DiscrepancyScope.LINE, lineNumber, code, field,
                expectedValue, actualValue, severity);
    }

    private static String lineField(int lineNumber, String columnName) {
        return "lines[" + lineNumber + "]." + columnName;
    }

    private static String normalized(String value) {
        return value == null ? null : value.strip();
    }
}
