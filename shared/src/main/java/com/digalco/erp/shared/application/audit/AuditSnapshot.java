package com.digalco.erp.shared.application.audit;

import java.util.List;
import java.util.Map;

public record AuditSnapshot(
        String documentKey,
        Map<String, AuditColumn> columns,
        List<AuditLineSnapshot> lines
) {
}
