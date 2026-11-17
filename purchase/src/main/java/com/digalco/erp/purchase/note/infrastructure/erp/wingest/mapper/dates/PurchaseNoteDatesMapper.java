package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.dates;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityDates;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.time.LocalDate;

public final class PurchaseNoteDatesMapper {

    private PurchaseNoteDatesMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeDates(entity, note);
    }

    // The dates are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        writeDates(entity, note);
    }

    // albfaccp has no FECENT column, so the delivery date of the document cannot be persisted:
    // it is a real limitation of the ERP, not an invented column. FECPED therefore carries the
    // ORDER date, which the domain requires and the rehydration needs, and FECALB carries the
    // issue date.
    private static void writeDates(PurchaseNoteEntity entity, PurchaseNote note) {
        DocumentDates dates = note == null ? null : note.dates();
        PurchaseNoteEntityDates target = entity.getDates();
        LocalDate issueDate = issueDate(dates);
        LocalDate orderDate = orderDate(dates);
        if (issueDate != null) {
            target.setFecalb(WingestDateTranslator.toColumn(issueDate));
        }
        if (orderDate != null) {
            target.setFecped(WingestDateTranslator.toColumn(orderDate));
        }
    }

    // The delivery date has no column, so it is absent on the read path too.
    public static DocumentDates toDomain(PurchaseNoteEntity entity) {
        PurchaseNoteEntityDates dates = entity.getDates();
        return new DocumentDates(
                Date.of(WingestDateTranslator.toDomain(dates.getFecalb())),
                null,
                Date.of(WingestDateTranslator.toDomain(dates.getFecped())));
    }

    // The issue date covers the note without issue date with the order date.
    private static LocalDate issueDate(DocumentDates dates) {
        if (dates == null) {
            return null;
        }
        LocalDate issueDate = dates.issueDate() == null ? null : dates.issueDate().value();
        return issueDate != null ? issueDate : orderDate(dates);
    }

    // The order date covers the note without order date with the issue date.
    private static LocalDate orderDate(DocumentDates dates) {
        if (dates == null || dates.orderDate() == null) {
            return null;
        }
        return dates.orderDate().value();
    }
}
