package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineItemMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ModernJsonLineHierarchyStrategy implements LineHierarchyRehydrationStrategy {

    @Override
    public List<LineHierarchy> resolve(List<SalesNoteLineEntity> entities) {
        List<LineHierarchy> hierarchies = new ArrayList<>();
        if (entities == null) {
            return hierarchies;
        }
        for (SalesNoteLineEntity entity : entities) {
            hierarchies.add(LineHierarchyFactory.create(lineNumber(entity),
                    SalesNoteLineItemMapper.toDomainHierarchyMetadata(payload(entity))));
        }
        return hierarchies;
    }

    private static Optional<LineCommentPayload> payload(SalesNoteLineEntity entity) {
        if (entity == null || entity.getItem() == null) {
            return Optional.empty();
        }
        return SalesNoteLineItemMapper.toDomainPayload(entity);
    }

    private static LineNumber lineNumber(SalesNoteLineEntity entity) {
        return SalesNoteLineIdentificationMapper.toDomainLineNumber(entity);
    }
}
