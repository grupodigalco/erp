package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityTraceability;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class PurchaseNoteLineTraceabilityMapper {

    // The serial numbers of a line travel in a single text column separated by this character.
    // Wingest stores them comma separated and without spaces (e.g. "GM0SBQHB,GM0SB3AQ,GM0SB36E").
    private static final String SERIAL_SEPARATOR = ",";

    // The read path tolerates the semicolon the bridge used to write: the rows already stored in
    // the database keep the legacy separator, so both delimiters are accepted when rehydrating.
    private static final String SERIAL_SEPARATOR_PATTERN = "[,;]";

    private PurchaseNoteLineTraceabilityMapper() {
    }

    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line, PurchaseNote note) {
        PurchaseNoteLineEntityTraceability target = entity.getTraceability();
        target.setSerie(serialNumbers(line));
        // The batch allocations of a line have no column in albfaclp, so they stay in the domain
        // only: exactly like in sales, the rehydration always returns an empty list of batches.
        if (!isForeignCurrency(note)) {
            // The Wingest DDL forbids null in these columns, so a line without foreign currency
            // persists zero. An update reuses the entity loaded from the database, so the columns
            // are cleared explicitly: a line that went from a foreign currency to euros would
            // otherwise keep the old amounts.
            clearForeignCurrency(target);
            return;
        }
        LineCommercialPricing pricing = line == null ? null : line.pricing();
        target.setPrediv(amount(pricing == null ? null : pricing.unitPrice()));
        target.setSubtotdiv(amount(pricing == null ? null : pricing.lineTotal()));
        // PUNVERDIV is an amount column and the domain has no source for it: the honest value is
        // zero. The exchange rate travels in ULTVAL of the header and in DocumentCurrency, so
        // nobody should turn this column back into a rate.
        target.setPunverdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
    }

    private static void clearForeignCurrency(PurchaseNoteLineEntityTraceability target) {
        BigDecimal zero = DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        target.setPrediv(zero);
        target.setSubtotdiv(zero);
        target.setPunverdiv(zero);
    }

    private static boolean isForeignCurrency(PurchaseNote note) {
        return note != null && note.currency() != null && note.currency().currency() != Currency.EUR;
    }

    public static List<SerialNumber> toDomainSerialNumbers(PurchaseNoteLineEntity entity) {
        String serie = entity.getTraceability().getSerie();
        List<SerialNumber> serialNumbers = new ArrayList<>();
        if (serie == null || serie.isBlank()) {
            return serialNumbers;
        }
        for (String part : serie.split(SERIAL_SEPARATOR_PATTERN)) {
            String value = part.trim();
            if (value.isEmpty()) {
                continue;
            }
            serialNumbers.add(new SerialNumber(value));
        }
        return serialNumbers;
    }

    private static String serialNumbers(PurchaseNoteLine line) {
        if (line == null || line.serialNumbers() == null || line.serialNumbers().isEmpty()) {
            return "";
        }
        StringBuilder serie = new StringBuilder();
        for (SerialNumber serialNumber : line.serialNumbers()) {
            if (serialNumber == null || serialNumber.value() == null) {
                continue;
            }
            if (serie.length() > 0) {
                serie.append(SERIAL_SEPARATOR);
            }
            serie.append(serialNumber.value());
        }
        return serie.toString();
    }

    private static BigDecimal amount(Amount value) {
        if (value == null || value.value() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return DecimalScales.scale(value.value(), DecimalScales.COLUMN_SCALE);
    }
}
