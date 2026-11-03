package com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata;

import com.digalco.erp.sales.note.domain.valueobjects.LineRole;

public record LineHierarchyMetadata(LineRole role, Integer parentLineNumber, boolean isMainComponent) {

    public static LineHierarchyMetadata standalone() {
        return new LineHierarchyMetadata(LineRole.STANDALONE, null, false);
    }

    // The envelope always carries a coherent hierarchy: a container role has no parent, a child role
    // always has one, the main-component flag belongs to a pack component and a parent is always
    // lower than its own line. A broken combination degrades instead of failing the read (ADR-007).
    public static LineHierarchyMetadata coherent(LineHierarchyMetadata metadata, Integer lineNumber) {
        if (metadata == null || metadata.role() == null) {
            return standalone();
        }
        LineRole role = metadata.role();
        if (role == LineRole.STANDALONE) {
            return standalone();
        }
        if (role == LineRole.PACK_HEADER) {
            return new LineHierarchyMetadata(LineRole.PACK_HEADER, null, false);
        }
        Integer parentLineNumber = metadata.parentLineNumber();
        if (parentLineNumber == null) {
            return standalone();
        }
        // Without a line number the comparison cannot be proven, so the parent is kept.
        if (lineNumber != null && parentLineNumber >= lineNumber) {
            return standalone();
        }
        boolean isMainComponent = role == LineRole.PACK_COMPONENT && metadata.isMainComponent();
        return new LineHierarchyMetadata(role, parentLineNumber, isMainComponent);
    }
}
