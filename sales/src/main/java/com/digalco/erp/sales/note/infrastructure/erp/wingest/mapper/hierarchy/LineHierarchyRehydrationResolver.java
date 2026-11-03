package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentCodec;

import java.util.List;

public final class LineHierarchyRehydrationResolver {

    private LineHierarchyRehydrationResolver() {
    }

    // The format is detected for the whole albaran: a single envelope means the modern format,
    // and no envelope at all means the legacy one.
    public static LineHierarchyRehydrationStrategy select(List<SalesNoteLineEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return new ModernJsonLineHierarchyStrategy();
        }
        for (SalesNoteLineEntity entity : entities) {
            if (entity == null || entity.getItem() == null) {
                continue;
            }
            if (LineCommentCodec.carriesEnvelope(entity.getItem().getComentar())) {
                return new ModernJsonLineHierarchyStrategy();
            }
        }
        return new LegacySkuReferenceLineHierarchyStrategy();
    }

    public static List<LineHierarchy> resolve(List<SalesNoteLineEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return List.of();
        }
        return select(entities).resolve(entities);
    }
}
