package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;

// The canonical translation between a domain date and a Wingest datetime column.
//
// Wingest stores every date column as datetime, so the bridge writes the start of the day and
// reads back the day the column belongs to. The translation is a pure helper and not a JPA
// AttributeConverter: the datetime physical contract is a property of the Wingest tables, not of
// the entity attribute.
//
// Every operation is null safe: a missing value stays missing instead of failing.
public final class WingestDateTranslator {

    private WingestDateTranslator() {
    }

    // The start of the day of the date.
    public static LocalDateTime toColumn(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    // The start of the day of the date plus the given days. The addition is clamped to the
    // representable range: a warranty that would run past the last representable day lands on
    // that last day instead of failing.
    public static LocalDateTime toColumn(LocalDate date, int daysToAdd) {
        if (date == null) {
            return null;
        }
        try {
            return date.plusDays(daysToAdd).atStartOfDay();
        } catch (DateTimeException ex) {
            return daysToAdd >= 0 ? LocalDate.MAX.atStartOfDay() : LocalDate.MIN.atStartOfDay();
        }
    }

    // The day the column belongs to.
    public static LocalDate toDomain(LocalDateTime column) {
        return column == null ? null : column.toLocalDate();
    }

    // The exclusive upper bound of an inclusive window of days: the start of the day after the
    // given day. The last representable day has no next day, so the bound is the largest
    // representable datetime and the window still covers that whole day instead of failing.
    public static LocalDateTime exclusiveUpperBound(LocalDate date) {
        if (date == null) {
            return null;
        }
        try {
            return date.plusDays(1).atStartOfDay();
        } catch (DateTimeException ex) {
            return LocalDateTime.MAX;
        }
    }

    // The ISO text of the day the column belongs to, as the audit snapshots serialize it.
    public static String toSnapshotText(LocalDateTime column) {
        return column == null ? null : column.toLocalDate().toString();
    }
}
