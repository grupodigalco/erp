package com.digalco.erp.shared.application.audit;

public record AuditDiscrepancy(
        String documentKey,
        AuditDiscrepancyScope scope,
        Integer lineNumber,
        AuditDiscrepancyCode code,
        AuditColumnKey field,
        String expectedValue,
        String actualValue,
        AuditDiscrepancySeverity severity
) {
}
