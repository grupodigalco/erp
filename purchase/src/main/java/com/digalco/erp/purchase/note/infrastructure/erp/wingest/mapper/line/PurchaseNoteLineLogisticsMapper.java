package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentDates;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityLogistics;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public final class PurchaseNoteLineLogisticsMapper {

    private PurchaseNoteLineLogisticsMapper() {
    }

    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line, PurchaseNote note) {
        PurchaseNoteLineEntityLogistics target = entity.getLogistics();
        LocalDate issueDate = issueDate(note);
        if (issueDate != null) {
            target.setFecent(WingestDateTranslator.toColumn(issueDate));
        }
        target.setPeso(weight(line));
        // The domain does not transport the volume of the line.
        target.setVol(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
    }

    public static Weight toDomainWeight(PurchaseNoteLineEntity entity) {
        BigDecimal peso = entity.getLogistics().getPeso();
        if (peso == null) {
            return Weight.ZERO;
        }
        // ADR-007 bypass: the weight comes from an already persisted row, so a legacy negative
        // value is rehydrated verbatim — the read path never throws.
        return new Weight(peso.setScale(PurchaseNoteDefaults.WEIGHT_SCALE, RoundingMode.HALF_UP));
    }

    private static LocalDate issueDate(PurchaseNote note) {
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

    private static BigDecimal weight(PurchaseNoteLine line) {
        if (line == null || line.weight() == null || line.weight().kilograms() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return DecimalScales.scale(line.weight().kilograms(), DecimalScales.COLUMN_SCALE);
    }
}
