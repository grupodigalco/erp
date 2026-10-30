package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityIdentification;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;

import java.util.Optional;

public final class SalesNoteLineIdentificationMapper {

    // The internal counter of the line: the primary key of the row is the identity of the
    // insertion, so this column never carries information.
    private static final int LINE_COUNTER = 0;

    private SalesNoteLineIdentificationMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note) {
        SalesNoteLineEntityIdentification target = entity.getIdentification();
        target.setCan(SalesNoteDefaults.CHANNEL);
        target.setEjealb(note.exercise().value());
        target.setNumalb(note.number().value());
        target.setNumlin(lineNumber(line));
        target.setIdlinea(LINE_COUNTER);
    }

    public static LineHierarchy toDomainHierarchy(SalesNoteLineEntity entity) {
        Integer numlin = entity.getIdentification().getNumlin();
        LineNumber lineNumber = numlin == null ? null : new LineNumber(numlin);
        // The line table does not store the role of the line nor its parent, so the read path
        // rehydrates a standalone line instead of inventing a hierarchy (ADR-007).
        return new LineHierarchy(lineNumber, LineRole.STANDALONE, Optional.empty(), false);
    }

    private static Integer lineNumber(SalesNoteLine line) {
        if (line == null || line.hierarchy() == null || line.hierarchy().lineNumber() == null) {
            return 0;
        }
        return line.hierarchy().lineNumber().value();
    }
}
