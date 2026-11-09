package com.digalco.erp.shared.application.audit;

public final class AuditFieldLabel {

    private AuditFieldLabel() {
    }

    // The public field grammar stays stable ("KEY" in the header, "lines[N].KEY" in a line); only
    // the column identifier becomes semantic, so both modules render it from this single place.
    public static String of(AuditDiscrepancy discrepancy) {
        if (discrepancy.field() == null) {
            return null;
        }
        if (discrepancy.scope() == AuditDiscrepancyScope.HEADER || discrepancy.lineNumber() == null) {
            return discrepancy.field().name();
        }
        return "lines[" + discrepancy.lineNumber() + "]." + discrepancy.field().name();
    }
}
