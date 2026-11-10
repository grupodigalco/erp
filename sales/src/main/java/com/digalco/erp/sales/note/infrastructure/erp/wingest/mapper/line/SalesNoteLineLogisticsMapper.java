package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyType;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityLogistics;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class SalesNoteLineLogisticsMapper {

    // The location flag of Wingest: the domain does not transport a location for the line.
    private static final String LOCATION_FLAG = "0";

    // The weight of the domain keeps three decimals, like the weight of the line.
    private static final int WEIGHT_SCALE = 3;

    private SalesNoteLineLogisticsMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note) {
        SalesNoteLineEntityLogistics target = entity.getLogistics();
        LocalDate issueDate = issueDate(note);
        if (issueDate != null) {
            target.setFecent(WingestDateTranslator.toColumn(issueDate));
            target.setFeccad(WingestDateTranslator.toColumn(issueDate));
            target.setFecgar(WingestDateTranslator.toColumn(issueDate, warrantyDays(line)));
        }
        target.setUbica(LOCATION_FLAG);
        target.setPeso(weight(line));
    }

    public static Weight toDomainWeight(SalesNoteLineEntity entity) {
        BigDecimal peso = entity.getLogistics().getPeso();
        return peso == null ? Weight.ZERO : new Weight(peso.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP));
    }

    // The line table stores the end of the warranty as a date and not the type of the coverage,
    // so the days are recovered from the difference between the two dates and the type is
    // rehydrated as the standard coverage (ADR-007).
    public static WarrantyCoverage toDomainWarranty(SalesNoteLineEntity entity) {
        LocalDateTime fecent = entity.getLogistics().getFecent();
        LocalDateTime fecgar = entity.getLogistics().getFecgar();
        if (fecent == null || fecgar == null) {
            return WarrantyCoverage.none();
        }
        long days = ChronoUnit.DAYS.between(WingestDateTranslator.toDomain(fecent),
                WingestDateTranslator.toDomain(fecgar));
        if (days <= 0) {
            return WarrantyCoverage.none();
        }
        return new WarrantyCoverage(WarrantyType.STANDARD, (int) days);
    }

    private static LocalDate issueDate(SalesNote note) {
        DocumentDates dates = note == null ? null : note.dates();
        if (dates == null) {
            return null;
        }
        if (dates.issueDate() != null && dates.issueDate().value() != null) {
            return dates.issueDate().value();
        }
        if (dates.orderDate() != null && dates.orderDate().value() != null) {
            return dates.orderDate().value();
        }
        return null;
    }

    private static int warrantyDays(SalesNoteLine line) {
        if (line == null || line.warranty() == null) {
            return 0;
        }
        return line.warranty().days();
    }

    private static BigDecimal weight(SalesNoteLine line) {
        if (line == null || line.weight() == null || line.weight().kilograms() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return DecimalScales.scale(line.weight().kilograms(), DecimalScales.COLUMN_SCALE);
    }
}
