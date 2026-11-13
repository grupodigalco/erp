package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.identification.PurchaseNoteDocumentKeyMapper;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

// The builder of the audit snapshot of a purchase note. The expected side and the actual side go
// through this same builder, so both are normalized in exactly the same way and the comparison
// is exact instead of approximate.
public final class PurchaseNoteAuditSnapshotMapper {

    private PurchaseNoteAuditSnapshotMapper() {
    }

    // The snapshot of the note as the external ERP holds it. The expected side and the actual
    // side go through this same builder, so both are normalized in exactly the same way.
    public static AuditSnapshot toSnapshot(PurchaseNoteEntity entity, List<PurchaseNoteLineEntity> lines) {
        return new AuditSnapshot(documentKey(entity), headerColumns(entity), lineSnapshots(lines));
    }

    // The key of the document in the form the ERP stores it: the exercise with two digits and the
    // number of the note. The rule lives in a single mapper, so the snapshot and the read by
    // date range always build the very same key.
    private static String documentKey(PurchaseNoteEntity entity) {
        if (entity == null || entity.getId() == null) {
            return PurchaseNoteDocumentKeyMapper.toDocumentKey(null, null);
        }
        return PurchaseNoteDocumentKeyMapper.toDocumentKey(entity.getId().getEjealb(), entity.getId().getNumalb());
    }

    // The 6 comparable columns of the header: the ones whose value comes from the payload of
    // Datom. The identity, the invoice state and the write only columns stay out. The map keys
    // are the semantic keys of the shared audit engine: the physical name of the column is the
    // business of this adapter only.
    private static Map<AuditColumnKey, AuditColumn> headerColumns(PurchaseNoteEntity entity) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(AuditColumnKey.PROVIDER_CODE, exact(integer(entity.getIdentification().getCodpro())));
        columns.put(AuditColumnKey.PAYMENT_METHOD, exact(text(entity.getCommercialConditions().getForpag())));
        columns.put(AuditColumnKey.ISSUE_DATE, exact(date(entity.getDates().getFecalb())));
        columns.put(AuditColumnKey.TAX_BASE_1, exact(amount(entity.getTotals().getImpbas1())));
        columns.put(AuditColumnKey.TAX_AMOUNT_1, exact(amount(entity.getTotals().getImpiva1())));
        columns.put(AuditColumnKey.TOTAL_AMOUNT, exact(amount(entity.getTotals().getTotfac())));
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
    // The map keys are the semantic keys of the shared audit engine, never the physical name.
    private static AuditLineSnapshot toLineSnapshot(PurchaseNoteLineEntity line) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        Integer lineNumber = line.getIdentification().getNumlin();
        columns.put(AuditColumnKey.LINE_NUMBER, exact(integer(lineNumber)));
        columns.put(AuditColumnKey.ARTICLE_CODE, exact(text(line.getItem().getCodart())));
        columns.put(AuditColumnKey.LINE_DESCRIPTION, truncatable(text(line.getItem().getDesmod())));
        columns.put(AuditColumnKey.ORDERED_QUANTITY, exact(quantity(line.getItem().getCanped())));
        columns.put(AuditColumnKey.SHIPPED_QUANTITY, exact(quantity(line.getItem().getCanser())));
        columns.put(AuditColumnKey.UNIT_PRICE, exact(amount(line.getPricing().getPre())));
        columns.put(AuditColumnKey.UNIT_COST, exact(amount(line.getPricing().getPrecos())));
        columns.put(AuditColumnKey.LINE_SUBTOTAL, exact(amount(line.getPricing().getSubtot())));
        return new AuditLineSnapshot(lineNumber == null ? 0 : lineNumber, columns);
    }

    // The amounts travel at the scale of the column of the ERP, so both sides of a comparison
    // carry the same number of decimals.
    private static String amount(BigDecimal value) {
        return scaled(value, DecimalScales.COLUMN_SCALE);
    }

    private static String quantity(BigDecimal value) {
        return scaled(value, PurchaseNoteDefaults.QUANTITY_SCALE);
    }

    private static String scaled(BigDecimal value, int scale) {
        if (value == null) {
            return "null";
        }
        return DecimalScales.scale(value, scale).toPlainString();
    }

    // The dates travel as the day they belong to: the writer stores the start of the day and the
    // ERP may have touched the time part.
    private static String date(LocalDateTime value) {
        if (value == null) {
            return "null";
        }
        return WingestDateTranslator.toSnapshotText(value);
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
