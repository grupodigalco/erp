package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.dates;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityDates;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.time.LocalDate;

public final class SalesNoteDatesMapper {

    private SalesNoteDatesMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        writeDates(entity, note);
    }

    // The three dates are pure content of the document, so an update writes them exactly like a
    // creation does.
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        writeDates(entity, note);
    }

    private static void writeDates(SalesNoteEntity entity, SalesNote note) {
        DocumentDates dates = note.dates();
        SalesNoteEntityDates target = entity.getDates();
        LocalDate issueDate = issueDate(dates);
        LocalDate deliveryDate = deliveryDate(dates);
        LocalDate orderDate = orderDate(dates);
        if (issueDate != null) {
            target.setFecalb(WingestDateTranslator.toColumn(issueDate));
        }
        if (deliveryDate != null) {
            target.setFecent(WingestDateTranslator.toColumn(deliveryDate));
        }
        if (orderDate != null) {
            target.setFecped(WingestDateTranslator.toColumn(orderDate));
        }
    }

    public static DocumentDates toDomain(SalesNoteEntity entity) {
        SalesNoteEntityDates dates = entity.getDates();
        return new DocumentDates(
                Date.of(WingestDateTranslator.toDomain(dates.getFecalb())),
                Date.of(WingestDateTranslator.toDomain(dates.getFecent())),
                Date.of(WingestDateTranslator.toDomain(dates.getFecped())));
    }

    private static LocalDate issueDate(DocumentDates dates) {
        if (dates == null) {
            return null;
        }
        LocalDate issueDate = dates.issueDate() == null ? null : dates.issueDate().value();
        return issueDate != null ? issueDate : orderDate(dates);
    }

    private static LocalDate deliveryDate(DocumentDates dates) {
        if (dates == null) {
            return null;
        }
        LocalDate deliveryDate = dates.deliveryDate() == null ? null : dates.deliveryDate().value();
        return deliveryDate != null ? deliveryDate : orderDate(dates);
    }

    private static LocalDate orderDate(DocumentDates dates) {
        if (dates == null || dates.orderDate() == null) {
            return null;
        }
        return dates.orderDate().value();
    }
}
