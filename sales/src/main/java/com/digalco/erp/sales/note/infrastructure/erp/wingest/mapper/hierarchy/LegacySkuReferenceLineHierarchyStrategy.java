package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.hierarchy;

import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineHierarchyMetadata;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LegacySkuReferenceLineHierarchyStrategy implements LineHierarchyRehydrationStrategy {

    // A row written before the envelope existed points at its parent through the article code of
    // the parent. The parent is an earlier line of the same document, so the hierarchy is resolved
    // across lines instead of line by line.
    @Override
    public List<LineHierarchy> resolve(List<SalesNoteLineEntity> entities) {
        int size = entities == null ? 0 : entities.size();
        List<LineHierarchy> hierarchies = new ArrayList<>(size);
        if (size == 0) {
            return hierarchies;
        }
        Map<String, RegisteredLine> registry = new HashMap<>();
        boolean[] hasChildren = new boolean[size];
        boolean[] isChild = new boolean[size];
        Integer[] parentLineNumber = new Integer[size];

        for (int index : processingOrder(entities)) {
            String comment = comment(entities.get(index));
            if (!comment.isEmpty()) {
                RegisteredLine parent = registry.get(comment);
                if (parent != null) {
                    isChild[index] = true;
                    parentLineNumber[index] = parent.lineNumber();
                    hasChildren[parent.index()] = true;
                }
            }
            // The own article code is registered after the line is processed, so a line whose
            // comment holds its own article code never points at itself. The first occurrence of
            // an article code wins.
            String articleCode = articleCode(entities.get(index));
            if (!articleCode.isEmpty()) {
                registry.putIfAbsent(articleCode, new RegisteredLine(index, numlin(entities.get(index))));
            }
        }

        for (int index = 0; index < size; index++) {
            hierarchies.add(LineHierarchyFactory.create(lineNumber(entities.get(index)),
                    metadata(hasChildren[index], isChild[index], parentLineNumber[index])));
        }
        return hierarchies;
    }

    // The lines are processed in the order of their line number, because a child points at an
    // earlier line. A line without a line number goes last, and the order of the input is kept
    // for equal keys.
    private static List<Integer> processingOrder(List<SalesNoteLineEntity> entities) {
        List<Integer> order = new ArrayList<>(entities.size());
        for (int index = 0; index < entities.size(); index++) {
            order.add(index);
        }
        order.sort((left, right) -> compareLineNumbers(numlin(entities.get(left)),
                numlin(entities.get(right))));
        return order;
    }

    // A line without a line number goes last, because it cannot be placed in the order of the
    // document.
    private static int compareLineNumbers(Integer left, Integer right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return Integer.compare(left, right);
    }

    // A line that was pointed at becomes the container of its children, and a container has no
    // parent of its own.
    private static LineHierarchyMetadata metadata(boolean hasChildren, boolean isChild,
                                                  Integer parentLineNumber) {
        if (hasChildren) {
            return new LineHierarchyMetadata(LineRole.PACK_HEADER, null, false);
        }
        if (isChild) {
            return new LineHierarchyMetadata(LineRole.WORKSHOP_EXTENSION, parentLineNumber, false);
        }
        return LineHierarchyMetadata.standalone();
    }

    private static LineNumber lineNumber(SalesNoteLineEntity entity) {
        return SalesNoteLineIdentificationMapper.toDomainLineNumber(entity);
    }

    private static Integer numlin(SalesNoteLineEntity entity) {
        LineNumber lineNumber = lineNumber(entity);
        return lineNumber == null ? null : lineNumber.value();
    }

    private static String articleCode(SalesNoteLineEntity entity) {
        if (entity == null || entity.getItem() == null) {
            return "";
        }
        return trimmed(entity.getItem().getCodart());
    }

    private static String comment(SalesNoteLineEntity entity) {
        if (entity == null || entity.getItem() == null) {
            return "";
        }
        return trimmed(entity.getItem().getComentar());
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    private record RegisteredLine(int index, Integer lineNumber) {
    }
}
