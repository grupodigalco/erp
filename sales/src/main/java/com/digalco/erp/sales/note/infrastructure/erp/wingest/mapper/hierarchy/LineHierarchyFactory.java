package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineHierarchyMetadata;

import java.util.Optional;

public final class LineHierarchyFactory {

    private LineHierarchyFactory() {
    }

    // The metadata is normalised so the rehydrated line is always structurally coherent, but the
    // read path stays relaxed: an impossible combination degrades instead of throwing (ADR-007
    // read path). Every strategy builds its hierarchy here, so the coherence rules live in one
    // place.
    public static LineHierarchy create(LineNumber lineNumber, LineHierarchyMetadata metadata) {
        Integer lineNumberValue = lineNumber == null ? null : lineNumber.value();
        LineHierarchyMetadata coherent = LineHierarchyMetadata.coherent(metadata, lineNumberValue);
        Optional<LineNumber> parent = coherent.parentLineNumber() == null
                ? Optional.empty()
                : Optional.of(new LineNumber(coherent.parentLineNumber()));
        return new LineHierarchy(lineNumber, coherent.role(), parent, coherent.isMainComponent());
    }
}
