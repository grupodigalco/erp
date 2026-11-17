package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.audit;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityAudit;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

import java.time.temporal.WeekFields;

public final class PurchaseNoteAuditMapper {

    private PurchaseNoteAuditMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note, long idCompra) {
        PurchaseNoteEntityAudit audit = entity.getAudit();
        audit.setCodusu(PurchaseNoteDefaults.USER_CODE);
        audit.setComunica(PurchaseNoteDefaults.COMMUNICATION_FLAG);
        // The purchase identifier is a Wingest-internal sequence: the counter service allocates it
        // and the mapper is the single owner of the audit block, so it writes it here (ADR-026).
        audit.setIdcompra(idCompra);
        audit.setSemana(isoWeekOf(note.dates()));
    }

    // The audit block mixes the adapter constants with the data derived from the document: an
    // update rewrites only the derived data, because the constants and the internal counter
    // belong to the persisted row (ADR-026).
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        entity.getAudit().setSemana(isoWeekOf(note.dates()));
    }

    // The week belongs to the document, not to the moment of the write: the issue date makes the
    // column reproducible and the order date covers the note without issue date.
    private static int isoWeekOf(DocumentDates dates) {
        if (dates == null) {
            return 0;
        }
        Date date = dates.issueDate();
        if (date == null || date.value() == null) {
            date = dates.orderDate();
        }
        if (date == null || date.value() == null) {
            return 0;
        }
        return date.value().get(WeekFields.ISO.weekOfWeekBasedYear());
    }
}
