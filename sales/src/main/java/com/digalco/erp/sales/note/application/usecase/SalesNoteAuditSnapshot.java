package com.digalco.erp.sales.note.application.usecase;

import java.util.List;
import java.util.Map;

public record SalesNoteAuditSnapshot(
        String documentKey,
        Map<String, SalesNoteAuditColumn> columns,
        List<SalesNoteLineAuditSnapshot> lines
) {
}
