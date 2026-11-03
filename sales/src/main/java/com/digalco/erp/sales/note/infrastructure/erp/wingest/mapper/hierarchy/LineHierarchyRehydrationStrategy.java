package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;

import java.util.List;

public interface LineHierarchyRehydrationStrategy {

    List<LineHierarchy> resolve(List<SalesNoteLineEntity> entities);
}
