package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityIdentification;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.identification.PurchaseNoteIdentificationMapper;

public final class PurchaseNoteLineIdentificationMapper {

    private PurchaseNoteLineIdentificationMapper() {
    }

    // The line identifier is reserved by the Wingest counter service, so the caller owns it:
    // the mapper only writes the value it is given.
    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line, PurchaseNote note,
                                 int idlinea) {
        PurchaseNoteLineEntityIdentification target = entity.getIdentification();
        // The channel of the line is the channel of its header: the line table holds a foreign key
        // to the header table, so both rows must carry the same rule of the integration.
        target.setCan(PurchaseNoteDefaults.CHANNEL);
        target.setEjealb(PurchaseNoteIdentificationMapper.toStoredExercise(note.id().exercise()));
        target.setNumalb(note.id().number().value());
        target.setNumlin(toColumnNumber(line));
        target.setIdlinea(idlinea);
    }

    // The number of line the mapper writes into NUMLIN: the reconciliation of the gateway pairs
    // the lines by this key, so both have to agree on it.
    public static Integer toColumnNumber(PurchaseNoteLine line) {
        if (line == null || line.lineNumber() == null) {
            return 0;
        }
        return line.lineNumber().value();
    }
}
