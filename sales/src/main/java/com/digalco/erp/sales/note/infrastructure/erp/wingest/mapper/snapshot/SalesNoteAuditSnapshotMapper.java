package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentCodec;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentPayload;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineHierarchyMetadata;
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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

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

    private SalesNoteAuditSnapshotMapper() {
    }

    // The snapshot of the note as the external ERP holds it. The expected side and the actual
    // side go through this same builder, so both are normalized in exactly the same way.
    public static AuditSnapshot toSnapshot(SalesNoteEntity entity, List<SalesNoteLineEntity> lines) {
        return new AuditSnapshot(documentKey(entity), headerColumns(entity), lineSnapshots(lines));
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

    // The 58 comparable columns of the header, in the order of ADR-040 section 2.6. The map keys
    // are the semantic keys of the shared audit engine: the physical name of the column is the
    // business of this adapter only.
    private static Map<AuditColumnKey, AuditColumn> headerColumns(SalesNoteEntity entity) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(AuditColumnKey.EXERCISE, exact(integer(entity.getId() == null ? null : entity.getId().getEjealb())));
        columns.put(AuditColumnKey.CUSTOMER_CODE, exact(integer(entity.getIdentification().getCodcli())));
        columns.put(AuditColumnKey.BILLING_SERIES, exact(integer(entity.getIdentification().getSerfac())));
        columns.put(AuditColumnKey.ISSUE_DATE, exact(date(entity.getDates().getFecalb())));
        columns.put(AuditColumnKey.ENTRY_DATE, exact(date(entity.getDates().getFecent())));
        columns.put(AuditColumnKey.ORDER_DATE, exact(date(entity.getDates().getFecped())));
        columns.put(AuditColumnKey.INVOICE_TYPE, exact(text(entity.getCommercialConditions().getTipfac())));
        columns.put(AuditColumnKey.PAYMENT_METHOD, exact(text(entity.getCommercialConditions().getForpag())));
        columns.put(AuditColumnKey.NUMBER_OF_PAYMENTS, exact(integer(entity.getCommercialConditions().getNumpag())));
        columns.put(AuditColumnKey.PAYMENT_PRIORITY, exact(integer(entity.getCommercialConditions().getPripag())));
        columns.put(AuditColumnKey.FIRST_PAYMENT_DAY, exact(integer(entity.getCommercialConditions().getDiapag1())));
        columns.put(AuditColumnKey.SECOND_PAYMENT_DAY, exact(integer(entity.getCommercialConditions().getDiapag2())));
        columns.put(AuditColumnKey.DELIVERY_POSTAL_CODE, exact(text(entity.getShipping().getCodposenv())));
        columns.put(AuditColumnKey.CARRIER_CODE, exact(integer(entity.getShipping().getCodtra())));
        columns.put(AuditColumnKey.SHIPPING_TYPE, truncatable(text(entity.getShipping().getTippor())));
        columns.put(AuditColumnKey.SHIPPING_AMOUNT, exact(amount(entity.getShipping().getImppor())));
        columns.put(AuditColumnKey.TRACKING_NUMBER, truncatable(text(entity.getShipping().getTracking())));
        columns.put(AuditColumnKey.WEB_TRACKING_NUMBER, truncatable(text(entity.getShipping().getWebtracking())));
        columns.put(AuditColumnKey.WEIGHT, exact(amount(entity.getShipping().getPeso())));
        columns.put(AuditColumnKey.ORDER_REFERENCE, truncatable(text(entity.getReferences().getSuped())));
        columns.put(AuditColumnKey.PUBLIC_OBSERVATIONS, exact(text(entity.getReferences().getObserva())));
        columns.put(AuditColumnKey.INTERNAL_OBSERVATIONS, exact(text(entity.getReferences().getObsint())));
        columns.put(AuditColumnKey.VAT_REGIME, exact(text(entity.getTaxConfiguration().getRegiva())));
        columns.put(AuditColumnKey.TAX_RATE_1, exact(taxRate(entity.getTaxConfiguration().getTpciva1())));
        columns.put(AuditColumnKey.TAX_RATE_2, exact(taxRate(entity.getTaxConfiguration().getTpciva2())));
        columns.put(AuditColumnKey.TAX_RATE_3, exact(taxRate(entity.getTaxConfiguration().getTpciva3())));
        columns.put(AuditColumnKey.TAX_RATE_4, exact(taxRate(entity.getTaxConfiguration().getTpciva4())));
        columns.put(AuditColumnKey.TAX_RATE_5, exact(taxRate(entity.getTaxConfiguration().getTpciva5())));
        columns.put(AuditColumnKey.CURRENCY_CODE, exact(text(entity.getTaxConfiguration().getCoddiv())));
        columns.put(AuditColumnKey.EXCHANGE_RATE, exact(exchangeRate(entity.getTaxConfiguration().getUltval())));
        columns.put(AuditColumnKey.TAX_BASE_1, exact(amount(entity.getTotals().getImpbas1())));
        columns.put(AuditColumnKey.TAX_BASE_2, exact(amount(entity.getTotals().getImpbas2())));
        columns.put(AuditColumnKey.TAX_BASE_3, exact(amount(entity.getTotals().getImpbas3())));
        columns.put(AuditColumnKey.TAX_BASE_4, exact(amount(entity.getTotals().getImpbas4())));
        columns.put(AuditColumnKey.TAX_BASE_5, exact(amount(entity.getTotals().getImpbas5())));
        columns.put(AuditColumnKey.TAX_AMOUNT_1, exact(amount(entity.getTotals().getImpiva1())));
        columns.put(AuditColumnKey.TAX_AMOUNT_2, exact(amount(entity.getTotals().getImpiva2())));
        columns.put(AuditColumnKey.TAX_AMOUNT_3, exact(amount(entity.getTotals().getImpiva3())));
        columns.put(AuditColumnKey.TAX_AMOUNT_4, exact(amount(entity.getTotals().getImpiva4())));
        columns.put(AuditColumnKey.TAX_AMOUNT_5, exact(amount(entity.getTotals().getImpiva5())));
        columns.put(AuditColumnKey.WITHHOLDING_RATE, exact(withholdingRate(entity.getTotals().getTanirpf())));
        columns.put(AuditColumnKey.WITHHOLDING_TAX_BASE, exact(amount(entity.getTotals().getImpbasirpf())));
        columns.put(AuditColumnKey.WITHHOLDING_TAX_AMOUNT, exact(amount(entity.getTotals().getImpirpf())));
        columns.put(AuditColumnKey.TOTAL_AMOUNT, exact(amount(entity.getTotals().getTotfac())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TOTAL, exact(amount(entity.getForeignCurrency().getTotdiv())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_EXPENSE, exact(amount(entity.getForeignCurrency().getGasfindiv())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_AMOUNT, exact(amount(entity.getForeignCurrency().getImpirpfdiv())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_BASE, exact(amount(entity.getForeignCurrency().getIbirpfdiv())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_1, exact(amount(entity.getForeignCurrency().getImpbas1div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_2, exact(amount(entity.getForeignCurrency().getImpbas2div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_3, exact(amount(entity.getForeignCurrency().getImpbas3div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_4, exact(amount(entity.getForeignCurrency().getImpbas4div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_5, exact(amount(entity.getForeignCurrency().getImpbas5div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_1, exact(amount(entity.getForeignCurrency().getImpiva1div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_2, exact(amount(entity.getForeignCurrency().getImpiva2div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_3, exact(amount(entity.getForeignCurrency().getImpiva3div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_4, exact(amount(entity.getForeignCurrency().getImpiva4div())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_5, exact(amount(entity.getForeignCurrency().getImpiva5div())));
        return columns;
    }

    private static List<AuditLineSnapshot> lineSnapshots(List<SalesNoteLineEntity> lines) {
        List<AuditLineSnapshot> snapshots = new ArrayList<>();
        if (lines == null) {
            return snapshots;
        }
        for (SalesNoteLineEntity line : lines) {
            snapshots.add(toLineSnapshot(line));
        }
        return snapshots;
    }

    // The 17 comparable columns of a line, in the order of ADR-040 section 2.6. The map keys are
    // the semantic keys of the shared audit engine, never the physical name of the column.
    private static AuditLineSnapshot toLineSnapshot(SalesNoteLineEntity line) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        Integer lineNumber = line.getIdentification().getNumlin();
        columns.put(AuditColumnKey.LINE_NUMBER, exact(integer(lineNumber)));
        columns.put(AuditColumnKey.ARTICLE_CODE, exact(text(line.getItem().getCodart())));
        columns.put(AuditColumnKey.LINE_DESCRIPTION, truncatable(text(line.getItem().getDesmod())));
        columns.put(AuditColumnKey.LINE_COMMENT, truncatable(comment(line.getItem().getComentar())));
        columns.put(AuditColumnKey.ORDERED_QUANTITY, exact(amount(line.getItem().getCanped())));
        columns.put(AuditColumnKey.UNIT_PRICE, exact(amount(line.getPricing().getPreven())));
        columns.put(AuditColumnKey.UNIT_COST, exact(amount(line.getPricing().getPrecos())));
        columns.put(AuditColumnKey.DISCOUNT_PERCENTAGE, exact(discountPercentage(line.getPricing().getTandto())));
        columns.put(AuditColumnKey.LINE_SUBTOTAL, exact(amount(line.getPricing().getSubtot())));
        columns.put(AuditColumnKey.LINE_NET_AMOUNT, exact(amount(line.getPricing().getNeto())));
        columns.put(AuditColumnKey.ARTICLE_VAT_TYPE, exact(text(line.getPricing().getTipivaart())));
        columns.put(AuditColumnKey.LINE_ENTRY_DATE, exact(date(line.getLogistics().getFecent())));
        columns.put(AuditColumnKey.LINE_GUARANTEE_DATE, exact(date(line.getLogistics().getFecgar())));
        columns.put(AuditColumnKey.LINE_WEIGHT, exact(amount(line.getLogistics().getPeso())));
        columns.put(AuditColumnKey.SERIAL_NUMBERS, exact(serialNumbers(line.getTraceability().getSerie())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_UNIT_PRICE, exact(amount(line.getTraceability().getPrediv())));
        columns.put(AuditColumnKey.FOREIGN_CURRENCY_SUBTOTAL, exact(amount(line.getTraceability().getSubtotdiv())));
        return new AuditLineSnapshot(lineNumber == null ? 0 : lineNumber, columns);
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
        return scaled(value, DecimalScales.COLUMN_SCALE);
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
        return scaled(value, SalesNoteDefaults.DISCOUNT_PERCENTAGE_SCALE);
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
