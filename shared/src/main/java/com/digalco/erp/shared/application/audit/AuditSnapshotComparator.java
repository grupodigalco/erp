package com.digalco.erp.shared.application.audit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class AuditSnapshotComparator {

    private AuditSnapshotComparator() {
    }

    // The snapshot values are already normalized by their producer: amounts at scale 6 in base
    // currency, dates as LocalDate and text already truncated by the writer. This comparator never
    // re-normalizes, it only strips the surrounding whitespace of SQL Server char(n) padding.
    public static List<AuditDiscrepancy> compare(AuditSnapshot expected, AuditSnapshot actual) {
        List<AuditDiscrepancy> discrepancies = new ArrayList<>();
        discrepancies.addAll(headerDiscrepancies(expected, actual));
        discrepancies.addAll(lineDiscrepancies(expected, actual));
        return List.copyOf(discrepancies);
    }

    // NOTE_MISSING_IN_ERP and NOTE_UNEXPECTED_IN_ERP are document level structural checks and
    // belong to the use cases, not to this comparator.
    private static List<AuditDiscrepancy> headerDiscrepancies(AuditSnapshot expected, AuditSnapshot actual) {
        List<AuditDiscrepancy> discrepancies = new ArrayList<>();
        for (Map.Entry<String, AuditColumn> entry : expected.columns().entrySet()) {
            String name = entry.getKey();
            AuditColumn expectedColumn = entry.getValue();
            AuditColumn actualColumn = actual.columns().get(name);
            if (actualColumn == null) {
                discrepancies.add(headerMismatch(expected.documentKey(), name, normalized(expectedColumn.value()), null,
                        AuditDiscrepancySeverity.ERROR));
                continue;
            }
            String expectedValue = normalized(expectedColumn.value());
            String actualValue = normalized(actualColumn.value());
            if (!Objects.equals(expectedValue, actualValue)) {
                discrepancies.add(headerMismatch(expected.documentKey(), name, expectedValue, actualValue,
                        severityOf(expectedColumn)));
            }
        }
        for (Map.Entry<String, AuditColumn> entry : actual.columns().entrySet()) {
            if (expected.columns().containsKey(entry.getKey())) {
                continue;
            }
            discrepancies.add(headerMismatch(expected.documentKey(), entry.getKey(), null,
                    normalized(entry.getValue().value()), AuditDiscrepancySeverity.ERROR));
        }
        return discrepancies;
    }

    private static List<AuditDiscrepancy> lineDiscrepancies(AuditSnapshot expected, AuditSnapshot actual) {
        List<AuditDiscrepancy> discrepancies = new ArrayList<>();
        Map<Integer, AuditLineSnapshot> actualLines = new LinkedHashMap<>();
        for (AuditLineSnapshot actualLine : actual.lines()) {
            actualLines.put(actualLine.lineNumber(), actualLine);
        }
        for (AuditLineSnapshot expectedLine : expected.lines()) {
            int lineNumber = expectedLine.lineNumber();
            AuditLineSnapshot actualLine = actualLines.get(lineNumber);
            if (actualLine == null) {
                discrepancies.add(lineDiscrepancy(expected.documentKey(), AuditDiscrepancyCode.LINE_MISSING_IN_ERP,
                        lineNumber, null, null, null, AuditDiscrepancySeverity.ERROR));
                continue;
            }
            discrepancies.addAll(lineColumnDiscrepancies(expected.documentKey(), expectedLine, actualLine));
        }
        Set<Integer> expectedLineNumbers = new HashSet<>();
        for (AuditLineSnapshot expectedLine : expected.lines()) {
            expectedLineNumbers.add(expectedLine.lineNumber());
        }
        for (AuditLineSnapshot actualLine : actual.lines()) {
            if (expectedLineNumbers.contains(actualLine.lineNumber())) {
                continue;
            }
            discrepancies.add(lineDiscrepancy(expected.documentKey(), AuditDiscrepancyCode.LINE_UNEXPECTED_IN_ERP,
                    actualLine.lineNumber(), null, null, null, AuditDiscrepancySeverity.WARNING));
        }
        return discrepancies;
    }

    private static List<AuditDiscrepancy> lineColumnDiscrepancies(String documentKey,
                                                                   AuditLineSnapshot expectedLine,
                                                                   AuditLineSnapshot actualLine) {
        List<AuditDiscrepancy> discrepancies = new ArrayList<>();
        int lineNumber = expectedLine.lineNumber();
        for (Map.Entry<String, AuditColumn> entry : expectedLine.columns().entrySet()) {
            String name = entry.getKey();
            AuditColumn expectedColumn = entry.getValue();
            AuditColumn actualColumn = actualLine.columns().get(name);
            String field = lineField(lineNumber, name);
            if (actualColumn == null) {
                discrepancies.add(lineDiscrepancy(documentKey, AuditDiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber,
                        field, normalized(expectedColumn.value()), null, AuditDiscrepancySeverity.ERROR));
                continue;
            }
            String expectedValue = normalized(expectedColumn.value());
            String actualValue = normalized(actualColumn.value());
            if (!Objects.equals(expectedValue, actualValue)) {
                discrepancies.add(lineDiscrepancy(documentKey, AuditDiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber,
                        field, expectedValue, actualValue, severityOf(expectedColumn)));
            }
        }
        for (Map.Entry<String, AuditColumn> entry : actualLine.columns().entrySet()) {
            if (expectedLine.columns().containsKey(entry.getKey())) {
                continue;
            }
            discrepancies.add(lineDiscrepancy(documentKey, AuditDiscrepancyCode.LINE_FIELD_MISMATCH, lineNumber,
                    lineField(lineNumber, entry.getKey()), null, normalized(entry.getValue().value()),
                    AuditDiscrepancySeverity.ERROR));
        }
        return discrepancies;
    }

    private static AuditDiscrepancySeverity severityOf(AuditColumn column) {
        return column.kind() == AuditColumnKind.TRUNCATABLE
                ? AuditDiscrepancySeverity.WARNING
                : AuditDiscrepancySeverity.ERROR;
    }

    private static AuditDiscrepancy headerMismatch(String documentKey, String field, String expectedValue,
                                                   String actualValue, AuditDiscrepancySeverity severity) {
        return new AuditDiscrepancy(documentKey, AuditDiscrepancyScope.HEADER, null,
                AuditDiscrepancyCode.HEADER_FIELD_MISMATCH, field, expectedValue, actualValue, severity);
    }

    private static AuditDiscrepancy lineDiscrepancy(String documentKey, AuditDiscrepancyCode code, int lineNumber,
                                                    String field, String expectedValue, String actualValue,
                                                    AuditDiscrepancySeverity severity) {
        return new AuditDiscrepancy(documentKey, AuditDiscrepancyScope.LINE, lineNumber, code, field,
                expectedValue, actualValue, severity);
    }

    private static String lineField(int lineNumber, String columnName) {
        return "lines[" + lineNumber + "]." + columnName;
    }

    private static String normalized(String value) {
        return value == null ? null : value.strip();
    }
}
