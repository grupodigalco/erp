package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntityId;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The builder of the audit snapshot of a purchase note. The expected side and the actual side go
// through this same builder, so both are normalized in exactly the same way and the comparison
// is exact instead of approximate.
public final class PurchaseNoteAuditSnapshotMapper {

    // The document key of the note: the exercise as the ERP stores it and the number of the note.
    private static final int EXERCISE_DIGITS = 2;
    private static final int NUMBER_DIGITS = 6;

    private PurchaseNoteAuditSnapshotMapper() {
    }

    // The snapshot of the note as the external ERP holds it. The expected side and the actual
    // side go through this same builder, so both are normalized in exactly the same way.
    public static AuditSnapshot toSnapshot(PurchaseNoteEntity entity, List<PurchaseNoteLineEntity> lines) {
        return new AuditSnapshot(documentKey(entity), headerColumns(entity), lineSnapshots(lines));
    }

    // The key of the document in the form the ERP stores it: the exercise with two digits and the
    // number of the note. Both sides of a comparison build it here, so they always agree on it.
    private static String documentKey(PurchaseNoteEntity entity) {
        PurchaseNoteEntityId id = entity == null ? null : entity.getId();
        String exercise = id == null || id.getEjealb() == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + EXERCISE_DIGITS + "d", id.getEjealb());
        String number = id == null || id.getNumalb() == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + NUMBER_DIGITS + "d", id.getNumalb());
        return exercise + "/" + number;
    }

    // The 6 comparable columns of the header: the ones whose value comes from the payload of
    // Datom. The identity, the invoice state and the write only columns stay out.
    private static Map<String, AuditColumn> headerColumns(PurchaseNoteEntity entity) {
        Map<String, AuditColumn> columns = new LinkedHashMap<>();
        columns.put("CODPRO", exact(integer(entity.getIdentification().getCodpro())));
        columns.put("FORPAG", exact(text(entity.getCommercialConditions().getForpag())));
        columns.put("FECALB", exact(date(entity.getDates().getFecalb())));
        columns.put("IMPBAS1", exact(amount(entity.getTotals().getImpbas1())));
        columns.put("IMPIVA1", exact(amount(entity.getTotals().getImpiva1())));
        columns.put("TOTFAC", exact(amount(entity.getTotals().getTotfac())));
        return columns;
    }

    private static List<AuditLineSnapshot> lineSnapshots(List<PurchaseNoteLineEntity> lines) {
        List<AuditLineSnapshot> snapshots = new ArrayList<>();
        if (lines == null) {
            return snapshots;
        }
        for (PurchaseNoteLineEntity line : lines) {
            snapshots.add(toLineSnapshot(line));
        }
        return snapshots;
    }

    // The 8 comparable columns of a line: the ones whose value comes from the payload of Datom.
    private static AuditLineSnapshot toLineSnapshot(PurchaseNoteLineEntity line) {
        Map<String, AuditColumn> columns = new LinkedHashMap<>();
        Integer lineNumber = line.getIdentification().getNumlin();
        columns.put("NUMLIN", exact(integer(lineNumber)));
        columns.put("CODART", exact(text(line.getItem().getCodart())));
        columns.put("DESMOD", truncatable(text(line.getItem().getDesmod())));
        columns.put("CANPED", exact(quantity(line.getItem().getCanped())));
        columns.put("CANSER", exact(quantity(line.getItem().getCanser())));
        columns.put("PRE", exact(amount(line.getPricing().getPre())));
        columns.put("PRECOS", exact(amount(line.getPricing().getPrecos())));
        columns.put("SUBTOT", exact(amount(line.getPricing().getSubtot())));
        return new AuditLineSnapshot(lineNumber == null ? 0 : lineNumber, columns);
    }

    // The amounts travel at the scale of the column of the ERP, so both sides of a comparison
    // carry the same number of decimals.
    private static String amount(BigDecimal value) {
        return scaled(value, PurchaseNoteDefaults.AMOUNT_SCALE);
    }

    private static String quantity(BigDecimal value) {
        return scaled(value, PurchaseNoteDefaults.QUANTITY_SCALE);
    }

    private static String scaled(BigDecimal value, int scale) {
        if (value == null) {
            return "null";
        }
        return PurchaseNoteDefaults.scale(value, scale).toPlainString();
    }

    // The dates travel as the day they belong to: the writer stores the start of the day and the
    // ERP may have touched the time part.
    private static String date(LocalDateTime value) {
        if (value == null) {
            return "null";
        }
        return value.toLocalDate().toString();
    }

    private static String integer(Integer value) {
        if (value == null) {
            return "null";
        }
        return String.valueOf(value);
    }

    // The text travels raw: the comparator strips the padding of the char(n) columns.
    private static String text(String value) {
        if (value == null) {
            return "null";
        }
        return value;
    }

    private static AuditColumn exact(String value) {
        return new AuditColumn(value, AuditColumnKind.EXACT);
    }

    private static AuditColumn truncatable(String value) {
        return new AuditColumn(value, AuditColumnKind.TRUNCATABLE);
    }
}
