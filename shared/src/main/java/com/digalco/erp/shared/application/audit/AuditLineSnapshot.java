package com.digalco.erp.shared.application.audit;

import java.util.Map;

public record AuditLineSnapshot(
        int lineNumber,
        Map<String, AuditColumn> columns
) {
}
