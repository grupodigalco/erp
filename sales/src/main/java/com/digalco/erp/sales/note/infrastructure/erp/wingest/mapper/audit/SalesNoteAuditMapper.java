package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.audit;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityAudit;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;

import java.time.temporal.WeekFields;

public final class SalesNoteAuditMapper {

    private SalesNoteAuditMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note, long idVenta) {
        SalesNoteEntityAudit audit = entity.getAudit();
        audit.setCodusu(SalesNoteDefaults.USER_CODE);
        audit.setUsuario(SalesNoteDefaults.USER_CODE);
        audit.setCodope(SalesNoteDefaults.OPERATOR_CODE);
        audit.setComunica(SalesNoteDefaults.COMMUNICATION_FLAG);
        // The sale identifier is a Wingest-internal sequence: the counter service allocates it
        // and the mapper is the single owner of the audit block, so it writes it here.
        audit.setIdventa(idVenta);
        audit.setImpporman(true);
        writeDerivedColumns(audit, note);
    }

    // The audit block mixes the adapter constants with the data derived from the document: an
    // update rewrites only the derived data, because the constants and the internal counter
    // belong to the persisted row (ADR-026).
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        writeDerivedColumns(entity.getAudit(), note);
    }

    private static void writeDerivedColumns(SalesNoteEntityAudit audit, SalesNote note) {
        audit.setSemana(isoWeekOf(note.dates()));
        audit.setWebnum(webNumberOf(note.references()));
    }

    // The week belongs to the document, not to the moment of the write: the issue date makes the
    // column reproducible and the order date covers the note without issue date (D7).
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

    // The column holds a number, so a reference that is not numeric cannot be projected: it is
    // written as zero instead of a truncated value.
    private static long webNumberOf(References references) {
        if (references == null) {
            return 0L;
        }
        NoteReference reference = references.webOrderReference();
        if (reference == null || reference.value() == null) {
            return 0L;
        }
        try {
            return Long.parseLong(reference.value().trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
