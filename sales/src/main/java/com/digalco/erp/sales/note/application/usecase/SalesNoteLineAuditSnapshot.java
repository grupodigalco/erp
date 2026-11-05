package com.digalco.erp.sales.note.application.usecase;

import java.util.Map;

public record SalesNoteLineAuditSnapshot(
        int lineNumber,
        Map<String, SalesNoteAuditColumn> columns
) {
}
