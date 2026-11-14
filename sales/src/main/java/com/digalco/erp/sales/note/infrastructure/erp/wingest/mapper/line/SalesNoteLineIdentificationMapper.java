package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityIdentification;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.identification.SalesNoteIdentificationMapper;

public final class SalesNoteLineIdentificationMapper {

    private SalesNoteLineIdentificationMapper() {
    }

    // The line identifier is reserved by the Wingest counter service, so the caller owns it:
    // the mapper only writes the value it is given.
    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note, int idlinea) {
        SalesNoteLineEntityIdentification target = entity.getIdentification();
        target.setCan(SalesNoteDefaults.CHANNEL);
        target.setEjealb(SalesNoteIdentificationMapper.toStoredExercise(note.id().exercise()));
        target.setNumalb(note.id().number().value());
        target.setNumlin(toColumnNumber(line));
        target.setIdlinea(idlinea);
    }

    // The read path never throws: a line without its identification group, or without a line
    // number, is a line without a number.
    public static LineNumber toDomainLineNumber(SalesNoteLineEntity entity) {
        if (entity == null || entity.getIdentification() == null) {
            return null;
        }
        Integer numlin = entity.getIdentification().getNumlin();
        return numlin == null ? null : new LineNumber(numlin);
    }

    // The number of line the mapper writes into NUMLIN: the reconciliation of the gateway pairs
    // the lines by this key, so both have to agree on it.
    public static Integer toColumnNumber(SalesNoteLine line) {
        if (line == null || line.hierarchy() == null || line.hierarchy().lineNumber() == null) {
            return 0;
        }
        return line.hierarchy().lineNumber().value();
    }
}
