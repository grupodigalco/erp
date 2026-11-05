package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.sales.note.application.usecase.AuditColumnKind;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAuditColumn;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAuditSnapshot;
import com.digalco.erp.sales.note.application.usecase.SalesNoteLineAuditSnapshot;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentCodec;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentPayload;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineHierarchyMetadata;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

// The builder of the audit snapshot of a sales note. The expected side and the actual side go
// through this same builder, so both are normalized in exactly the same way and the comparison
// is exact instead of approximate.
public final class SalesNoteAuditSnapshotMapper {

    // The document key of the note: the exercise as the ERP stores it and the number of the note.
    private static final int EXERCISE_DIGITS = 2;
    private static final int NUMBER_DIGITS = 6;

    // The serial numbers of a line travel in a single text column and the reader accepts both
    // delimiters, so the column is compared as a set.
    private static final String SERIAL_SEPARATOR_PATTERN = "[,;]";
    private static final String SERIAL_SEPARATOR = ",";

    // The discount percentage of a line travels in a numeric(6,2) column, so it is compared with
    // two decimals, exactly like the writer writes it.
    private static final int DISCOUNT_SCALE = 2;

    private SalesNoteAuditSnapshotMapper() {
    }

    // The snapshot of the note as the external ERP holds it. The expected side and the actual
    // side go through this same builder, so both are normalized in exactly the same way.
    public static SalesNoteAuditSnapshot toSnapshot(SalesNoteEntity entity, List<SalesNoteLineEntity> lines) {
        return new SalesNoteAuditSnapshot(documentKey(entity), headerColumns(entity), lineSnapshots(lines));
    }

    // The key of the document in the form the ERP stores it: the exercise with two digits and the
    // number of the note. Both sides of a comparison and the subtraction of the batch build it
    // here, so they always agree on it.
    private static String documentKey(SalesNoteEntity entity) {
        SalesNoteEntityId id = entity == null ? null : entity.getId();
        String exercise = id == null || id.getEjealb() == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + EXERCISE_DIGITS + "d", id.getEjealb());
        String number = id == null || id.getNumalb() == null
                ? "null"
                : String.format(Locale.ROOT, "%0" + NUMBER_DIGITS + "d", id.getNumalb());
        return exercise + "/" + number;
    }

    // The 56 comparable columns of the header, in the order of ADR-040 section 2.6.
    private static Map<String, SalesNoteAuditColumn> headerColumns(SalesNoteEntity entity) {
        Map<String, SalesNoteAuditColumn> columns = new LinkedHashMap<>();
        columns.put("EJEALB", exact(integer(entity.getId() == null ? null : entity.getId().getEjealb())));
        columns.put("CODCLI", exact(integer(entity.getIdentification().getCodcli())));
        columns.put("SERFAC", exact(integer(entity.getIdentification().getSerfac())));
        columns.put("FECALB", exact(date(entity.getDates().getFecalb())));
        columns.put("FECENT", exact(date(entity.getDates().getFecent())));
        columns.put("FECPED", exact(date(entity.getDates().getFecped())));
        columns.put("TIPFAC", exact(text(entity.getCommercialConditions().getTipfac())));
        columns.put("NUMPAG", exact(integer(entity.getCommercialConditions().getNumpag())));
        columns.put("PRIPAG", exact(integer(entity.getCommercialConditions().getPripag())));
        columns.put("DIAPAG1", exact(integer(entity.getCommercialConditions().getDiapag1())));
        columns.put("DIAPAG2", exact(integer(entity.getCommercialConditions().getDiapag2())));
        columns.put("CODTRA", exact(integer(entity.getShipping().getCodtra())));
        columns.put("TIPPOR", truncatable(text(entity.getShipping().getTippor())));
        columns.put("IMPPOR", exact(amount(entity.getShipping().getImppor())));
        columns.put("TRACKING", truncatable(text(entity.getShipping().getTracking())));
        columns.put("WEBTRACKING", truncatable(text(entity.getShipping().getWebtracking())));
        columns.put("PESO", exact(amount(entity.getShipping().getPeso())));
        columns.put("SUPED", truncatable(text(entity.getReferences().getSuped())));
        columns.put("OBSERVA", exact(text(entity.getReferences().getObserva())));
        columns.put("OBSINT", exact(text(entity.getReferences().getObsint())));
        columns.put("REGIVA", exact(text(entity.getTaxConfiguration().getRegiva())));
        columns.put("TPCIVA1", exact(taxRate(entity.getTaxConfiguration().getTpciva1())));
        columns.put("TPCIVA2", exact(taxRate(entity.getTaxConfiguration().getTpciva2())));
        columns.put("TPCIVA3", exact(taxRate(entity.getTaxConfiguration().getTpciva3())));
        columns.put("TPCIVA4", exact(taxRate(entity.getTaxConfiguration().getTpciva4())));
        columns.put("TPCIVA5", exact(taxRate(entity.getTaxConfiguration().getTpciva5())));
        columns.put("CODDIV", exact(text(entity.getTaxConfiguration().getCoddiv())));
        columns.put("ULTVAL", exact(exchangeRate(entity.getTaxConfiguration().getUltval())));
        columns.put("IMPBAS1", exact(amount(entity.getTotals().getImpbas1())));
        columns.put("IMPBAS2", exact(amount(entity.getTotals().getImpbas2())));
        columns.put("IMPBAS3", exact(amount(entity.getTotals().getImpbas3())));
        columns.put("IMPBAS4", exact(amount(entity.getTotals().getImpbas4())));
        columns.put("IMPBAS5", exact(amount(entity.getTotals().getImpbas5())));
        columns.put("IMPIVA1", exact(amount(entity.getTotals().getImpiva1())));
        columns.put("IMPIVA2", exact(amount(entity.getTotals().getImpiva2())));
        columns.put("IMPIVA3", exact(amount(entity.getTotals().getImpiva3())));
        columns.put("IMPIVA4", exact(amount(entity.getTotals().getImpiva4())));
        columns.put("IMPIVA5", exact(amount(entity.getTotals().getImpiva5())));
        columns.put("TANIRPF", exact(withholdingRate(entity.getTotals().getTanirpf())));
        columns.put("IMPBASIRPF", exact(amount(entity.getTotals().getImpbasirpf())));
        columns.put("IMPIRPF", exact(amount(entity.getTotals().getImpirpf())));
        columns.put("TOTFAC", exact(amount(entity.getTotals().getTotfac())));
        columns.put("TOTDIV", exact(amount(entity.getForeignCurrency().getTotdiv())));
        columns.put("GASFINDIV", exact(amount(entity.getForeignCurrency().getGasfindiv())));
        columns.put("IMPIRPFDIV", exact(amount(entity.getForeignCurrency().getImpirpfdiv())));
        columns.put("IBIRPFDIV", exact(amount(entity.getForeignCurrency().getIbirpfdiv())));
        columns.put("IMPBAS1DIV", exact(amount(entity.getForeignCurrency().getImpbas1div())));
        columns.put("IMPBAS2DIV", exact(amount(entity.getForeignCurrency().getImpbas2div())));
        columns.put("IMPBAS3DIV", exact(amount(entity.getForeignCurrency().getImpbas3div())));
        columns.put("IMPBAS4DIV", exact(amount(entity.getForeignCurrency().getImpbas4div())));
        columns.put("IMPBAS5DIV", exact(amount(entity.getForeignCurrency().getImpbas5div())));
        columns.put("IMPIVA1DIV", exact(amount(entity.getForeignCurrency().getImpiva1div())));
        columns.put("IMPIVA2DIV", exact(amount(entity.getForeignCurrency().getImpiva2div())));
        columns.put("IMPIVA3DIV", exact(amount(entity.getForeignCurrency().getImpiva3div())));
        columns.put("IMPIVA4DIV", exact(amount(entity.getForeignCurrency().getImpiva4div())));
        columns.put("IMPIVA5DIV", exact(amount(entity.getForeignCurrency().getImpiva5div())));
        return columns;
    }

    private static List<SalesNoteLineAuditSnapshot> lineSnapshots(List<SalesNoteLineEntity> lines) {
        List<SalesNoteLineAuditSnapshot> snapshots = new ArrayList<>();
        if (lines == null) {
            return snapshots;
        }
        for (SalesNoteLineEntity line : lines) {
            snapshots.add(toLineSnapshot(line));
        }
        return snapshots;
    }

    // The 17 comparable columns of a line, in the order of ADR-040 section 2.6.
    private static SalesNoteLineAuditSnapshot toLineSnapshot(SalesNoteLineEntity line) {
        Map<String, SalesNoteAuditColumn> columns = new LinkedHashMap<>();
        Integer lineNumber = line.getIdentification().getNumlin();
        columns.put("NUMLIN", exact(integer(lineNumber)));
        columns.put("CODART", exact(text(line.getItem().getCodart())));
        columns.put("DESMOD", truncatable(text(line.getItem().getDesmod())));
        columns.put("COMENTAR", truncatable(comment(line.getItem().getComentar())));
        columns.put("CANPED", exact(amount(line.getItem().getCanped())));
        columns.put("PREVEN", exact(amount(line.getPricing().getPreven())));
        columns.put("PRECOS", exact(amount(line.getPricing().getPrecos())));
        columns.put("TANDTO", exact(discountPercentage(line.getPricing().getTandto())));
        columns.put("SUBTOT", exact(amount(line.getPricing().getSubtot())));
        columns.put("NETO", exact(amount(line.getPricing().getNeto())));
        columns.put("TIPIVAART", exact(text(line.getPricing().getTipivaart())));
        columns.put("FECENT", exact(date(line.getLogistics().getFecent())));
        columns.put("FECGAR", exact(date(line.getLogistics().getFecgar())));
        columns.put("PESO", exact(amount(line.getLogistics().getPeso())));
        columns.put("SERIE", exact(serialNumbers(line.getTraceability().getSerie())));
        columns.put("PREDIV", exact(amount(line.getTraceability().getPrediv())));
        columns.put("SUBTOTDIV", exact(amount(line.getTraceability().getSubtotdiv())));
        return new SalesNoteLineAuditSnapshot(lineNumber == null ? 0 : lineNumber, columns);
    }

    // COMENTAR carries the envelope of the hierarchy, so the decoded envelope is compared and not
    // the raw text: two encodings of the same hierarchy have to compare equal.
    //
    // The column is nevertheless TRUNCATABLE: a row written before the hierarchy feature
    // (ADR-034) holds the parent CODART instead of the envelope, and the legacy strategy
    // resolves that hierarchy across lines, which a per-line producer cannot do. Comparing such
    // a row against a modern envelope is a false positive, so the difference is reported as a
    // warning instead of an error.
    private static String comment(String raw) {
        if (raw == null) {
            return "null";
        }
        if (!LineCommentCodec.carriesEnvelope(raw)) {
            return raw;
        }
        Optional<LineCommentPayload> payload = LineCommentCodec.decode(raw);
        if (payload.isEmpty() || payload.get().hierarchy() == null) {
            return raw;
        }
        LineHierarchyMetadata hierarchy = payload.get().hierarchy();
        return hierarchy.role() + "|" + hierarchy.parentLineNumber() + "|" + hierarchy.isMainComponent();
    }

    // The serial numbers are compared as a set: the reader accepts both delimiters and the order
    // of the elements is not part of the value.
    private static String serialNumbers(String serie) {
        if (serie == null) {
            return "null";
        }
        TreeSet<String> values = new TreeSet<>();
        for (String part : serie.split(SERIAL_SEPARATOR_PATTERN)) {
            String value = part.trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return String.join(SERIAL_SEPARATOR, values);
    }

    // The amounts travel at the scale of the column of the ERP, so both sides of a comparison
    // carry the same number of decimals.
    private static String amount(BigDecimal value) {
        return scaled(value, SalesNoteDefaults.AMOUNT_SCALE);
    }

    private static String taxRate(BigDecimal value) {
        return scaled(value, SalesNoteDefaults.TAX_RATE_SCALE);
    }

    private static String withholdingRate(BigDecimal value) {
        return scaled(value, SalesNoteDefaults.WITHHOLDING_RATE_SCALE);
    }

    private static String exchangeRate(BigDecimal value) {
        return scaled(value, SalesNoteDefaults.EXCHANGE_RATE_SCALE);
    }

    // The discount percentage of the line travels with the scale of its column.
    private static String discountPercentage(BigDecimal value) {
        return scaled(value, DISCOUNT_SCALE);
    }

    private static String scaled(BigDecimal value, int scale) {
        if (value == null) {
            return "null";
        }
        return SalesNoteDefaults.scale(value, scale).toPlainString();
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

    private static SalesNoteAuditColumn exact(String value) {
        return new SalesNoteAuditColumn(value, AuditColumnKind.EXACT);
    }

    private static SalesNoteAuditColumn truncatable(String value) {
        return new SalesNoteAuditColumn(value, AuditColumnKind.TRUNCATABLE);
    }
}
